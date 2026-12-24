# 포트폴리오 서버 이미지 (10단계 02)
# 먼저 PC에서 jar를 만든다: .\gradlew.bat bootJar
# 이 파일은 그 jar를 JRE 21 위에 올리기만 한다 (빌드는 11단계 Jenkins가 맡을 일)

# [1] 바탕 이미지: Java 21 실행 환경(JRE)만 들어 있는 리눅스. 컴파일러(JDK)는 실행에 필요 없어서 뺀다
FROM eclipse-temurin:21-jre

# [2] 컨테이너 안에서 일할 폴더
WORKDIR /app

# [3] PC에서 만든 jar를 이미지 안으로 복사 (이름을 app.jar로 바꿔서)
COPY build/libs/meeting-room-reservation-0.0.1-SNAPSHOT.jar app.jar

# [4] 서버가 듣는 포트 (문서 역할. 실제로 여는 건 compose.yaml의 ports)
EXPOSE 8081

# [5] 컨테이너가 시작될 때 실행할 명령
ENTRYPOINT ["java", "-jar", "app.jar"]
