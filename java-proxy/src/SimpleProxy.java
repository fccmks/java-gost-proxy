import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * Простейший HTTP прокси-сервер на Java
 * Перенаправляет HTTP запросы на целевой сервер и возвращает ответ клиенту
 */
public class SimpleProxy {
    
    private final int proxyPort;
    private final ExecutorService threadPool;
    
    public SimpleProxy(int proxyPort) {
        this.proxyPort = proxyPort;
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
            
            // Извлекаем хост и порт из заголовка Host
            String host = null;
            int targetPort = 80;
            String line;
            
            while ((line = clientReader.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase().startsWith("host:")) {
                    String hostHeader = line.substring(5).trim();
                    if (hostHeader.contains(":")) {
                        String[] hostParts = hostHeader.split(":");
                        host = hostParts[0].trim();
                        targetPort = Integer.parseInt(hostParts[1].trim());
                    } else {
                        host = hostHeader.trim();
                    }
                    break;
                }
            }
            
            if (host == null) {
                sendErrorResponse(clientWriter, "400 Bad Request - Host header missing");
                return;
            }
            
            System.out.println("Перенаправление запроса на: " + host + ":" + targetPort);
            
            // Подключаемся к целевому серверу
            try (Socket targetSocket = new Socket(host, targetPort);
                 PrintWriter targetWriter = new PrintWriter(
                     targetSocket.getOutputStream(), true);
                 BufferedReader targetReader = new BufferedReader(
                     new InputStreamReader(targetSocket.getInputStream()))) {
                
                // Отправляем запрос на целевой сервер
                targetWriter.println(requestLine);
                targetWriter.println("Host: " + host + (targetPort != 80 ? ":" + targetPort : ""));
                
                // Пересылаем остальные заголовки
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
        int port = 8080; // Порт по умолчанию
        
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Некорректный номер порта. Используется порт 8080.");
            }
        }
        
        SimpleProxy proxy = new SimpleProxy(port);
        try {
            proxy.start();
        } catch (IOException e) {
            System.err.println("Ошибка запуска прокси-сервера: " + e.getMessage());
            System.exit(1);
        }
    }
}
