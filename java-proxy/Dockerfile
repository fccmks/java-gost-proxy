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

# Запускаем прокси-сервер
CMD ["java", "SimpleProxy", "8080"]
