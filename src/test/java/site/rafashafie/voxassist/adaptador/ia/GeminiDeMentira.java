package site.rafashafie.voxassist.adaptador.ia;

import com.google.genai.Client;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;

/** O "Gemini" dos testes: um servidor no próprio computador, para onde o SDK de verdade manda os pedidos. */
final class GeminiDeMentira {

    /** O caminho e o corpo de cada pedido recebido. */
    final List<String> pedidos = new ArrayList<>();
    private HttpServer servidor;

    void ligar(int status, String corpo, Duration demora) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        servidor.createContext("/", troca -> {
            String recebido = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            synchronized (pedidos) {
                pedidos.add(troca.getRequestURI().getPath() + " " + recebido);
            }
            try {
                Thread.sleep(demora);
            } catch (InterruptedException parado) {
                return;
            }
            byte[] resposta = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, resposta.length);
            troca.getResponseBody().write(resposta);
            troca.close();
        });
        servidor.start();
        Client.setDefaultBaseUrls(
                Optional.of("http://127.0.0.1:" + servidor.getAddress().getPort()), Optional.empty());
    }

    void desligar() {
        Client.setDefaultBaseUrls(Optional.empty(), Optional.empty());
        if (servidor != null) {
            servidor.stop(0);
        }
    }
}
