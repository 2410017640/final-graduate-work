# 后端镜像：Maven 构建 + JRE 运行（多阶段）
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 先拷贝 pom 单独解析依赖，利用镜像层缓存
COPY smart-rent-server/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline || true

COPY smart-rent-server/src ./src
RUN mvn -B -q -DskipTests clean package

FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app
ENV TZ=Asia/Shanghai
COPY --from=build /app/target/smart-rent-server-1.0.0.jar app.jar

EXPOSE 8081
ENTRYPOINT ["java", "-Dserver.port=8081", "-jar", "app.jar"]
