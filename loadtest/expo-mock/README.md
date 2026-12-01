# 가짜 Expo Push 서버 (WireMock)

부하 측정 때 실제 Expo 대신 응답한다. 앱과 다른 프로세스라 지연을 줘도 앱 스레드를 쓰지 않는다.

## 동작
- `POST /push/send` → ok ticket 1개, 지연은 로그정규 분포(가운데값 500ms, sigma 0.4)
  - 시드 데이터는 사용자당 기기 1대 기준이라 ticket을 1개만 준다. 기기를 여러 대로 늘리면 응답 템플릿으로 바꿔야 한다.
- 지연을 바꾸려면 `mappings/push-send.json`의 `delayDistribution`을 고치고 재시작한다.

## 실행
```powershell
docker compose up -d
$env:EXPO_PUSH_URI = "http://localhost:8089/push/send"
./gradlew bootRun --args='--spring.profiles.active=local'   # 저장소 루트에서
```

## 전체 장애 켜기·끄기 (재시작 없이)
```powershell
# 켜기: 모든 발송이 503
Invoke-RestMethod -Method Post http://localhost:8089/__admin/mappings -ContentType "application/json" -InFile outage/push-send-503.json
# 끄기: 정상 응답으로 복구
Invoke-RestMethod -Method Delete http://localhost:8089/__admin/mappings/6a4e9a52-6f31-4c1e-9d0b-0b8b5b0f0503
```
k6 스크립트에서도 같은 관리 API를 불러 테스트 중간에 장애를 켜고 끈다.

## 종료
```powershell
docker compose down
```
