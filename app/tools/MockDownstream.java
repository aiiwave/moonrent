import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

public class MockDownstream {

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9090;
        String mode = args.length > 1 ? args[1] : "ok";

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/notifications", exchange -> {
            String correlationId = exchange.getRequestHeaders().getFirst("X-Correlation-Id");
            exchange.getRequestBody().readAllBytes();
            System.out.println("POST /notifications correlationId=" + correlationId + " mode=" + mode);
            try {
                switch (mode) {
                    case "slow" -> Thread.sleep(5000);
                    default -> { }
                }
                int status = switch (mode) {
                    case "down" -> 503;
                    case "reject" -> 400;
                    default -> 204;
                };
                exchange.sendResponseHeaders(status, -1);
            } catch (Exception clientGaveUp) {

            }
            exchange.close();
        });
        server.start();
        System.out.println("mock downstream on http://127.0.0.1:" + port + " mode=" + mode);
    }
}
