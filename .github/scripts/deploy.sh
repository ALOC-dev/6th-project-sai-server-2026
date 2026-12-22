#!/bin/bash
# cd.yml이 SSM Run Command로 EC2에 보내 root 권한으로 실행하는 배포 스크립트.
# 새 jar로 바꿔 재시작하고, 헬스 체크에 실패하면 직전 jar로 되돌린 뒤 실패로 끝낸다.
# 저장소가 공개라 Actions 로그도 공개된다. 앱 로그는 여기서 출력하지 않는다.
set -eu

APP_DIR="${APP_DIR:-/opt/sai}"
JAR_URI="s3://sai-images-44278/deploy/sai.jar"
HEALTH_URL="http://localhost:8080/actuator/health"

is_healthy() {
  curl -fs -m 3 -o /dev/null "$HEALTH_URL"
}

# 최대 약 2분 동안 기다린다(평소 기동 약 20초).
# 뜨자마자 죽는 버전을 성공으로 보지 않게, 통과하면 10초 뒤 한 번 더 확인한다.
wait_healthy() {
  for _ in $(seq 1 40); do
    if is_healthy && sleep 10 && is_healthy; then
      return 0
    fi
    sleep 3
  done
  return 1
}

cd "$APP_DIR"

# 다 받은 뒤에 바꿔야 다운로드가 끊겨도 실행 중인 jar가 깨지지 않는다.
aws s3 cp "$JAR_URI" sai.jar.new --region ap-northeast-2 --only-show-errors
chown ec2-user:ec2-user sai.jar.new
cp -p sai.jar sai.jar.prev
mv -f sai.jar.new sai.jar

if systemctl restart sai && wait_healthy; then
  echo "배포 성공"
  exit 0
fi

echo "헬스 체크 실패: 직전 버전으로 되돌립니다. 원인은 서버에서 journalctl -u sai 로 확인하세요."
mv -f sai.jar.prev sai.jar
if systemctl restart sai && wait_healthy; then
  echo "되돌리기 성공: 직전 버전으로 동작 중입니다."
else
  echo "되돌리기 실패: 서버를 직접 확인해야 합니다."
fi
exit 1
