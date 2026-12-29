FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN sh gradlew shadowJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/*-all.jar bot.jar
RUN useradd --system kiwi && mkdir data && chown kiwi data
USER kiwi
# What the bot remembers, kept across containers.
VOLUME /app/data
ENTRYPOINT ["java", "-jar", "bot.jar"]
