package ro.nibiru.ui;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;

/** Serves exactly one file, the built server pack, at {@code /nibiru-pack.zip}. */
final class PackHost implements AutoCloseable {

    private final HttpServer server;

    PackHost(int port, Path zip) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", exchange -> {
            try (exchange) {
                boolean get = exchange.getRequestMethod().equals("GET");
                if (!get || !exchange.getRequestURI().getPath().equals("/nibiru-pack.zip") || !Files.isRegularFile(zip)) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                byte[] body = Files.readAllBytes(zip);
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
