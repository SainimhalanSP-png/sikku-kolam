# For a host that runs the site on its own computers, such as Render. On yours, run.bat is easier.
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /site
COPY pom.xml .
COPY src src
RUN mvn -B -ntp package -Dmaven.test.skip=true \
 && java -Djarmode=tools -jar target/sikku.jar extract --destination unpacked

FROM eclipse-temurin:25-jre
WORKDIR /site
COPY --from=build /site/unpacked .

# Visitors come from outside, passed on by the host's own network, and nothing they write here lasts.
ENV SIKKU_ADDRESS=0.0.0.0 \
    SIKKU_VISITORS=true \
    SERVER_TOMCAT_REMOTEIP_INTERNALPROXIES=10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,100.64.0.0/10,169.254.0.0/16,127.0.0.0/8,fc00::/7,fe80::/10,::1/128
EXPOSE 8080

# A free host has little memory and a slow processor. These settings go easy on both.
CMD ["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xmx256m", "-jar", "sikku.jar"]
