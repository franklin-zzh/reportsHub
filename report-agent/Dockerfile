# 报告推送本地 Agent - Docker 镜像
# 轻量：python:3.12-slim + pymysql/boto3/requests，运行 agent.py 守护循环
FROM python:3.12-slim

ENV TZ=Asia/Shanghai \
    PYTHONUNBUFFERED=1 \
    PIP_NO_CACHE_DIR=1

WORKDIR /app

# 先装依赖（利用镜像层缓存，requirements 不变时不会重复安装）
COPY requirements.txt .
RUN pip install --no-cache-dir -i https://pypi.tuna.tsinghua.edu.cn/simple -r requirements.txt

# Agent 脚本
COPY agent.py .

# 容器内固定路径约定（由 docker-compose 挂载，勿在 config.json 中写宿主机路径）：
#   /app/config/config.json  配置文件（只读挂载）
#   /app/data/state.json     状态文件（持久化挂载，容器重启不丢）
#   /data/reports            报告根目录（只读挂载）
CMD ["python", "agent.py", "--config", "/app/config/config.json"]
