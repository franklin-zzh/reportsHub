package com.fmtsw.util;


import org.springframework.util.DigestUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.Map.Entry;

/**
 * @author zhangdf
 * @version 1.0
 * @description sign 签名工具类
 * @time 2023-07-04 23:27
 */
@Slf4j
public class SignUtils {
    public static boolean checkSign(Map map,long timeStamp, String secret, String sign){
        if(CollectionUtils.isEmpty(map)){
            log.info("checkSign map :: {}, timeStamp :: {}, secret :: {}, sign :: {}", map, timeStamp, secret, sign);
            return false;
        }
        Set<Entry<String, Object>> set = map.entrySet();
        Iterator<Entry<String, Object>> it = set.iterator();
        Map<String,String> pras = new HashMap<String, String>();
        List<String> keys = new ArrayList<String>();
        while (it.hasNext()) {
            Entry<String, Object> entry = it.next();
            String key = entry.getKey().trim();
            String value = String.valueOf(entry.getValue());
            if(!"sign".equals(key) && StringUtils.hasText(value)){
                keys.add(key);
                pras.put(key, value.trim());
            }
        }
        Collections.sort(keys);
        StringBuffer bf = new StringBuffer();
        try {
            for(int i=0;i<keys.size();i++){
                bf.append(keys.get(i)).append("=");
                bf.append(pras.get(keys.get(i))+"&");
            }
            bf.append(timeStamp).append("&").append(secret);
            log.info("checkSign client key :: {}, sign :: {}, md5 sign :: {}", bf.toString(), sign ,md5(bf.toString()));
            if(sign.equals(md5(bf.toString()))){
                return true;
            }
        } catch (Exception e) {
            log.error(e.getMessage(),e);
        }
        return false;
    }

    public static String generateSign(Map<String, Object> map, long timeStamp, String secret){
        try {
            Set<Entry<String, Object>> set = map.entrySet();
            Iterator<Entry<String, Object>> it = set.iterator();
            Map<String,String> pras = new HashMap<String, String>();
            List<String> keys = new ArrayList<String>();
            while (it.hasNext()) {
                Entry<String, Object> entry = it.next();
                String key = entry.getKey().trim();
                String value = String.valueOf(entry.getValue());
                if(!"sign".equals(key) && StringUtils.hasText(value)){
                    keys.add(key);
                    pras.put(key, value.trim());
                }
            }
            Collections.sort(keys);
            StringBuffer bf = new StringBuffer();
            for(int i=0;i<keys.size();i++){
                bf.append(keys.get(i)).append("=");
                bf.append(pras.get(keys.get(i))+"&");
            }
            bf.append(timeStamp).append("&").append(secret);
            log.info("generateSign key :: {}, md5 sign :: {}", bf.toString(), md5(bf.toString()));
            return md5(bf.toString());
        } catch (Exception e) {
            log.error(e.getMessage(),e);
        }
        return "";
    }

    /**
     * MD5加密
     * 
     * @param input 输入字符串
     * @return MD5哈希值
     */
    public static String md5(String input) {
        // 把字符串转成 byte 数组，指定编码，防止中文字符在不同操作系统乱码
        return DigestUtils.md5DigestAsHex(input.getBytes(StandardCharsets.UTF_8));
    }

}
