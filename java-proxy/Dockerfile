# Используем официальный образ OpenJDK
FROM openjdk:8u342-jdk-oracle

# Устанавливаем рабочую директорию
WORKDIR /app

# Копируем исходный код в контейнер
COPY src/SimpleProxy.java .

# Компилируем Java код
RUN javac SimpleProxy.java

# Порт, на котором работает прокси
EXPOSE 8080

# Переменные окружения для настройки прокси
ENV PROXY_PORT=8080
ENV TARGET_HOST=localhost
ENV TARGET_PORT=80

# Запускаем прокси-сервер с возможностью настройки через переменные окружения
CMD ["sh", "-c", "java SimpleProxy --proxy-port $PROXY_PORT --target-host $TARGET_HOST --target-port $TARGET_PORT"]
