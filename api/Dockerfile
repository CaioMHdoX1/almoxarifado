# ---- Etapa de build --------------------------------------------------------
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
# Baixa dependências antes de copiar o código — acelera rebuilds (cache do Docker)
RUN mvn -B dependency:go-offline
COPY src ./src

# Em produção (atrás de HTTPS de verdade, ver Caddyfile/docker-compose.prod.yml),
# o cookie de sessão deve exigir HTTPS. Em dev (HTTP puro em localhost),
# isso quebraria o login — por isso é um toggle de build, não algo fixo.
ARG SECURE_COOKIES=false
RUN if [ "$SECURE_COOKIES" = "true" ]; then \
      sed -i 's/<!-- *<secure>true<\/secure> *-->/<secure>true<\/secure>/' \
        src/main/webapp/WEB-INF/web.xml && \
      echo "Cookie de sessão: secure=true (produção/HTTPS)"; \
    else \
      echo "Cookie de sessão: secure=false (desenvolvimento/HTTP)"; \
    fi

RUN mvn -B clean package -DskipTests

# ---- Etapa de runtime -------------------------------------------------------
FROM tomcat:10.1-jdk21-temurin
# Remove apps de exemplo do Tomcat (docs, examples, manager) — não precisamos em produção
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /build/target/almoxaf-api.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080
