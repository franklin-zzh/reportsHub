package com.fmtsw.reportpush.service;

import com.fmtsw.config.ReportPushProperties;
import com.fmtsw.exception.BusinessException;
import com.fmtsw.reportpush.dto.IndexStatusDto;
import com.fmtsw.reportpush.entity.ReportFileIndex;
import com.fmtsw.reportpush.mapper.ReportFileIndexMapper;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 本地报告文件索引与智能匹配引擎
 * <p>
 * 背景：报告生成滞后于订单，且分布在报告根目录（{base-path}/{年月}/{批次}/reports/）下，
 * 手动查找极其繁琐。本服务维护一份内存索引：全量递归扫描报告根目录下所有 *.pdf
 * （文件名、绝对路径、大小、修改时间），再按「采样编码 + 姓名」双重校验为订单匹配报告文件。
 * </p>
 * <p>
 * 索引为 JVM 内存缓存（当前为单实例部署）：启动时自动异步扫描一次，操作员也可在页面
 * 点击「扫描/匹配报告文件」手动刷新，无需额外建表。文件量级（数千~数万）下全量重建毫秒级完成。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportFileIndexService {

    private final ReportPushProperties properties;
    private final ReportFileIndexMapper reportFileIndexMapper;

    /**
     * 索引条目：一个 PDF 文件
     */
    @Data
    public static class IndexedFile {
        /** 文件名（含 .pdf 后缀） */
        private String fileName;
        /** 绝对路径（规范化） */
        private String filePath;
        /** 文件大小（字节） */
        private long fileSize;
        /** 最后修改时间（epoch millis） */
        private long modifiedAt;
    }

    /**
     * 订单 → 报告文件匹配结果
     */
    @Data
    public static class MatchResult {
        /** 最佳匹配文件名（未匹配到时为空） */
        private String matchedFile;
        /** 最佳匹配文件路径（DB 命中时为 objectKey，仅用于排序/去重，不可作为本地路径） */
        private String matchedFilePath;
        /** 匹配方式中文描述（如「Agent-采样编码」「编码段+姓名」），未匹配时为空 */
        private String matchMethod;
        /** 全部候选文件名（按匹配得分降序，仅文件名） */
        private List<String> matchedFiles;
        /** 索引是否已初始化（false 表示尚无任何数据，前端提示先扫描/等待 Agent 同步） */
        private boolean indexed;
        /** 最佳候选为 Agent 上报记录时非空（云端直接登记，无需读本地文件） */
        private ReportFileIndex agentRecord;
    }

    /** 带得分的匹配候选 */
    @Data
    private static class ScoredFile {
        private final IndexedFile file;
        private final int score;
        private final String method;
        private final ReportFileIndex agentRecord;

        ScoredFile(IndexedFile file, int score, String method) {
            this(file, score, method, null);
        }

        ScoredFile(IndexedFile file, int score, String method, ReportFileIndex agentRecord) {
            this.file = file;
            this.score = score;
            this.method = method;
            this.agentRecord = agentRecord;
        }
    }

    /** 匹配得分：Agent 上报-采样编码精确绑定 */
    private static final int SCORE_AGENT_CODE = 200;
    /** 匹配得分：Agent 上报-姓名+机构命中 */
    private static final int SCORE_AGENT_NAME = 120;
    /** 匹配得分：采样编码完整命中 */
    private static final int SCORE_SAMPLE_CODE = 100;
    /** 匹配得分：采样编码段（'-' 后部分，如 HA103）命中（高于纯姓名，避免段命中被姓名覆盖） */
    private static final int SCORE_CODE_SEGMENT = 80;
    /** 匹配得分：姓名命中 */
    private static final int SCORE_NAME = 60;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 当前索引快照（volatile 保证可见性，扫描时整体替换） */
    private volatile List<IndexedFile> index = List.of();
    private volatile LocalDateTime lastScanTime;
    private volatile boolean scanning = false;

    private final ConcurrentHashMap<String, Pattern> wordPatternCache = new ConcurrentHashMap<>();

    /**
     * 启动时异步全量扫描一次（失败仅告警，可由操作员手动触发）
     */
    @PostConstruct
    public void init() {
        CompletableFuture.runAsync(() -> {
            try {
                scan();
            } catch (Exception e) {
                log.warn("启动时报告文件扫描失败（可稍后在页面手动触发扫描）：{}", e.getMessage());
            }
        });
    }

    /**
     * 全量扫描报告根目录下所有 PDF，重建索引
     *
     * @return 扫描后的索引状态
     */
    public IndexStatusDto scan() {
        String root = properties.getBasePath();
        if (!StringUtils.hasText(root)) {
            throw new BusinessException("报告根目录未配置（business.report-push.base-path）", "CONFIG_ERROR");
        }
        Path rootPath = Path.of(root);
        if (!Files.isDirectory(rootPath)) {
            throw BusinessException.validationError("报告根目录不存在：" + root
                    + "（本地开发请通过 REPORT_PUSH_BASE_PATH 指向本地测试目录，服务器部署保持默认即可）");
        }
        synchronized (this) {
            if (scanning) {
                throw BusinessException.validationError("扫描正在进行中，请稍候");
            }
            scanning = true;
        }
        try {
            long start = System.currentTimeMillis();
            List<IndexedFile> newIndex = new ArrayList<>();
            try (Stream<Path> walk = Files.walk(rootPath)) {
                walk.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
                        .forEach(p -> {
                            IndexedFile f = new IndexedFile();
                            f.setFileName(p.getFileName().toString());
                            f.setFilePath(p.toAbsolutePath().normalize().toString());
                            try {
                                f.setFileSize(Files.size(p));
                                f.setModifiedAt(Files.getLastModifiedTime(p).toMillis());
                            } catch (IOException ignored) {
                                // 属性读取失败不影响索引条目
                            }
                            newIndex.add(f);
                        });
            } catch (IOException e) {
                log.error("报告目录扫描失败：root={}", root, e);
                throw new BusinessException("报告目录扫描失败：" + e.getMessage(), "SCAN_ERROR");
            }
            index = newIndex;
            lastScanTime = LocalDateTime.now();
            log.info("报告文件索引已更新：共 {} 个 PDF，耗时 {}ms，根目录={}", newIndex.size(),
                    System.currentTimeMillis() - start, root);
            return status();
        } finally {
            scanning = false;
        }
    }

    /**
     * 当前索引状态（不触发扫描）
     */
    public IndexStatusDto status() {
        IndexStatusDto dto = new IndexStatusDto();
        dto.setScanning(scanning);
        dto.setFileCount(index.size());
        dto.setLastScanTime(lastScanTime != null ? lastScanTime.format(FMT) : null);
        dto.setRootPath(properties.getBasePath());
        dto.setRootExists(StringUtils.hasText(properties.getBasePath())
                && Files.isDirectory(Path.of(properties.getBasePath())));
        return dto;
    }

    /**
     * 索引是否已成功初始化（扫描过即可，即使 0 个文件）
     */
    public boolean isIndexReady() {
        return lastScanTime != null;
    }

    /**
     * 匹配数据是否可用：Agent 已上报过数据，或本地扫描索引已初始化
     * <p>
     * 线上部署时云端不访问本地目录，数据完全依赖 Agent 上报（report_file_index 表）。
     * </p>
     */
    public boolean isDataReady() {
        if (lastScanTime != null) {
            return true;
        }
        try {
            return reportFileIndexMapper.countAll() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 为订单匹配报告文件（Agent 上报表优先 + 本地扫描索引兜底）
     * <p>
     * 得分规则：
     * <ul>
     *   <li>Agent 上报-采样编码精确绑定：200（本地 Agent 已双重校验确认）</li>
     *   <li>Agent 上报-姓名+机构命中：120</li>
     *   <li>本地索引-完整采样编码命中：100；编码段命中：80；姓名命中：60</li>
     * </ul>
     * 得分 &gt; 0 即进入候选，按得分降序、上传/修改时间新者优先取最佳。
     * </p>
     *
     * @param sampleCode  订单采样编码（如 20260803-HA103）
     * @param patientName 患者姓名
     * @param agentName   机构名（限定时避免跨机构同名误匹配）
     */
    public MatchResult match(String sampleCode, String patientName, String agentName) {
        List<IndexedFile> files = index;
        MatchResult result = new MatchResult();
        result.setIndexed(lastScanTime != null);
        result.setMatchedFiles(List.of());

        List<ScoredFile> scored = new ArrayList<>();
        boolean dbHit = false;

        // 1) Agent 上报索引（DB 表）优先：采样编码精确绑定最可信
        if (StringUtils.hasText(sampleCode)) {
            ReportFileIndex byCode = reportFileIndexMapper.findBySampleCode(sampleCode);
            if (byCode != null && StringUtils.hasText(byCode.getObjectKey())) {
                dbHit = true;
                scored.add(new ScoredFile(toIndexedFile(byCode), SCORE_AGENT_CODE, "Agent-采样编码", byCode));
            }
        }
        // 姓名+机构限定（避免跨机构同名误匹配）
        if (StringUtils.hasText(patientName)) {
            List<ReportFileIndex> byName = reportFileIndexMapper.findByPatientNameAndAgent(patientName, agentName);
            for (ReportFileIndex r : byName) {
                if (r == null || !StringUtils.hasText(r.getObjectKey())) {
                    continue;
                }
                dbHit = true;
                boolean dup = scored.stream().anyMatch(s -> s.getFile().getFilePath().equals(r.getObjectKey()));
                if (!dup) {
                    scored.add(new ScoredFile(toIndexedFile(r), SCORE_AGENT_NAME, "Agent-姓名", r));
                }
            }
        }

        // 2) 本地扫描索引（内存，仅本地开发/云端可访问目录时）兜底
        if (!files.isEmpty()) {
            String codeSegment = extractCodeSegment(sampleCode);
            boolean hasCode = StringUtils.hasText(sampleCode);
            boolean hasName = StringUtils.hasText(patientName);
            for (IndexedFile f : files) {
                String fn = f.getFileName();
                int score = 0;
                List<String> methods = new ArrayList<>();
                if (hasCode && fn.contains(sampleCode)) {
                    score += SCORE_SAMPLE_CODE;
                    methods.add("采样编码");
                }
                if (codeSegment != null && containsWord(fn, codeSegment)) {
                    score += SCORE_CODE_SEGMENT;
                    methods.add("编码段");
                }
                if (hasName && fn.contains(patientName)) {
                    score += SCORE_NAME;
                    methods.add("姓名");
                }
                if (score > 0) {
                    scored.add(new ScoredFile(f, score, String.join("+", methods)));
                }
            }
        }

        result.setIndexed(dbHit || lastScanTime != null);
        if (scored.isEmpty()) {
            return result;
        }
        scored.sort(Comparator.comparingInt(ScoredFile::getScore).reversed()
                .thenComparing(Comparator.comparingLong((ScoredFile s) -> s.getFile().getModifiedAt()).reversed()));

        result.setMatchedFiles(scored.stream().map(s -> s.getFile().getFileName()).collect(Collectors.toList()));
        ScoredFile best = scored.get(0);
        result.setMatchedFile(best.getFile().getFileName());
        result.setMatchedFilePath(best.getFile().getFilePath());
        result.setMatchMethod(best.getMethod());
        result.setAgentRecord(best.getAgentRecord());
        return result;
    }

    /**
     * DB 上报记录 → 索引条目（filePath 暂存 objectKey，仅用于去重/排序；上传时优先走登记路径）
     */
    private IndexedFile toIndexedFile(ReportFileIndex r) {
        IndexedFile f = new IndexedFile();
        f.setFileName(r.getFileName());
        f.setFilePath(r.getObjectKey());
        f.setFileSize(r.getFileSize() != null ? r.getFileSize() : 0L);
        f.setModifiedAt(r.getUploadedAt() != null
                ? r.getUploadedAt().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                : 0L);
        return f;
    }

    /**
     * 按文件名在索引中查找（同名多文件时取修改时间最新者；未找到返回 null）
     */
    public IndexedFile findByFileName(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return null;
        }
        IndexedFile best = null;
        for (IndexedFile f : index) {
            if (fileName.equals(f.getFileName())) {
                if (best == null || f.getModifiedAt() > best.getModifiedAt()) {
                    best = f;
                }
            }
        }
        return best;
    }

    /**
     * 提取采样编码的「编码段」：取最后一个 '-' 之后的部分（如 20260803-HA103 → HA103）
     * <p>
     * 纯数字且过长的段（如 20000000289）不做子串匹配，避免误匹配；太短的段（&lt;3 位）同样跳过。
     * </p>
     */
    private String extractCodeSegment(String sampleCode) {
        if (!StringUtils.hasText(sampleCode)) {
            return null;
        }
        String s = sampleCode.trim();
        int idx = s.lastIndexOf('-');
        String seg = idx >= 0 ? s.substring(idx + 1) : s;
        if (seg.length() < 3) {
            return null;
        }
        boolean allDigits = seg.chars().allMatch(Character::isDigit);
        if (allDigits && seg.length() > 6) {
            return null;
        }
        return seg;
    }

    /**
     * 单词边界包含判断：word 两侧不能是字母/数字（避免 HA103 误匹配 HA1030）
     */
    private boolean containsWord(String text, String word) {
        Pattern p = wordPatternCache.computeIfAbsent(word,
                w -> Pattern.compile("(?<![A-Za-z0-9])" + Pattern.quote(w) + "(?![A-Za-z0-9])"));
        return p.matcher(text).find();
    }
}
