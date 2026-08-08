import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * Простейший HTTP прокси-сервер на Java
 * Перенаправляет HTTP запросы на целевой сервер и возвращает ответ клиенту
 */
public class SimpleProxy {
    
    private final int proxyPort;
    private final String targetHost;
    private final int targetPort;
    private final ExecutorService threadPool;
    
    public SimpleProxy(int proxyPort, String targetHost, int targetPort) {
        this.proxyPort = proxyPort;
        this.targetHost = targetHost;
        this.targetPort = targetPort;
        // Пул потоков для обработки множественных подключений
        this.threadPool = Executors.newFixedThreadPool(10);
    }
    
    public void start() throws IOException {
        ServerSocket serverSocket = new ServerSocket(proxyPort);
        System.out.println("Прокси-сервер запущен на порту " + proxyPort);
        
        try {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                threadPool.submit(() -> handleClient(clientSocket));
            }
        } finally {
            serverSocket.close();
            threadPool.shutdown();
        }
    }
    
    private void handleClient(Socket clientSocket) {
        try (Socket client = clientSocket;
             BufferedReader clientReader = new BufferedReader(
                 new InputStreamReader(client.getInputStream()));
             PrintWriter clientWriter = new PrintWriter(
                 client.getOutputStream(), true)) {
            
            // Читаем первую строку запроса (например: GET /path HTTP/1.1)
            String requestLine = clientReader.readLine();
            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }
            
            System.out.println("Получен запрос: " + requestLine);
            
            // Парсим метод, путь и версию HTTP
            String[] parts = requestLine.split(" ");
            if (parts.length < 3) {
                sendErrorResponse(clientWriter, "400 Bad Request");
                return;
            }
            
            String method = parts[0];
            String fullPath = parts[1];
            String httpVersion = parts[2];
            
            // Используем целевой хост и порт из конфигурации
            String host = targetHost;
            int port = targetPort;
            
            System.out.println("Перенаправление запроса на: " + host + ":" + port);
            
            // Подключаемся к целевому серверу
            try (Socket targetSocket = new Socket(host, port);
                 PrintWriter targetWriter = new PrintWriter(
                     targetSocket.getOutputStream(), true);
                 BufferedReader targetReader = new BufferedReader(
                     new InputStreamReader(targetSocket.getInputStream()))) {
                
                // Отправляем запрос на целевой сервер
                targetWriter.println(requestLine);
                targetWriter.println("Host: " + host + (port != 80 ? ":" + port : ""));
                
                // Пересылаем остальные заголовки
                String line;
                while ((line = clientReader.readLine()) != null && !line.isEmpty()) {
                    targetWriter.println(line);
                }
                targetWriter.println(); // Пустая строка для окончания заголовков
                
                // Читаем и отправляем ответ от целевого сервера клиенту
                String responseLine;
                while ((responseLine = targetReader.readLine()) != null) {
                    clientWriter.println(responseLine);
                }
                
                System.out.println("Ответ отправлен клиенту");
                
            } catch (IOException e) {
                System.err.println("Ошибка при подключении к целевому серверу: " + e.getMessage());
                sendErrorResponse(clientWriter, "502 Bad Gateway");
            }
            
        } catch (IOException e) {
            System.err.println("Ошибка при обработке клиента: " + e.getMessage());
        }
    }
    
    private void sendErrorResponse(PrintWriter writer, String error) {
        writer.println("HTTP/1.1 " + error);
        writer.println("Content-Type: text/plain");
        writer.println("Connection: close");
        writer.println();
        writer.println(error);
    }
    
    public static void main(String[] args) {
        int proxyPort = 8080; // Порт прокси по умолчанию
        String targetHost = "localhost"; // Целевой хост по умолчанию
        int targetPort = 80; // Целевой порт по умолчанию
        
        // Парсим аргументы командной строки
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--proxy-port") && i + 1 < args.length) {
                try {
                    proxyPort = Integer.parseInt(args[++i]);
                } catch (NumberFormatException e) {
                    System.err.println("Некорректный номер порта прокси. Используется порт 8080.");
                }
            } else if (args[i].equals("--target-host") && i + 1 < args.length) {
                targetHost = args[++i];
            } else if (args[i].equals("--target-port") && i + 1 < args.length) {
                try {
                    targetPort = Integer.parseInt(args[++i]);
                } catch (NumberFormatException e) {
                    System.err.println("Некорректный целевой порт. Используется порт 80.");
                }
            } else if (args[i].equals("--help") || args[i].equals("-h")) {
                printUsage();
                return;
            } else if (i == 0) {
                // Для обратной совместимости: первый аргумент без флага - это порт прокси
                try {
                    proxyPort = Integer.parseInt(args[i]);
                } catch (NumberFormatException e) {
                    System.err.println("Некорректный номер порта. Используется порт 8080.");
                }
            }
        }
        
        System.out.println("Конфигурация прокси-сервера:");
        System.out.println("  Порт прокси: " + proxyPort);
        System.out.println("  Целевой хост: " + targetHost);
        System.out.println("  Целевой порт: " + targetPort);
        
        SimpleProxy proxy = new SimpleProxy(proxyPort, targetHost, targetPort);
        try {
            proxy.start();
        } catch (IOException e) {
            System.err.println("Ошибка запуска прокси-сервера: " + e.getMessage());
            System.exit(1);
        }
    }
    
    private static void printUsage() {
        System.out.println("Использование: java SimpleProxy [опции]");
        System.out.println("Опции:");
        System.out.println("  --proxy-port <port>     Порт, на котором будет работать прокси (по умолчанию: 8080)");
        System.out.println("  --target-host <host>    Целевой хост для проксирования (по умолчанию: localhost)");
        System.out.println("  --target-port <port>    Целевой порт для проксирования (по умолчанию: 80)");
        System.out.println("  --help, -h              Показать эту справку");
        System.out.println();
        System.out.println("Примеры:");
        System.out.println("  java SimpleProxy --proxy-port 8080 --target-host example.com --target-port 80");
        System.out.println("  java SimpleProxy 9090 --target-host api.example.com --target-port 443");
    }
}
