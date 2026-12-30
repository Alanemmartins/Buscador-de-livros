package src.main.java;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

import java.util.regex.Matcher;
import java.util.regex.Pattern;


public class buscador{
    private static final String API_KEY = System.getenv("SERPAPI_KEY");

    static class OfertaLivro {
        String loja;
        String titulo;
        BigDecimal preco;
        String link;

        OfertaLivro( String loja, String titulo, BigDecimal preco, String link){
            this.loja = loja;
            this.titulo = titulo;
            this.preco = preco;
            this.link = link;
        }     
    }

public static void main(String[] args) {
    if (API_KEY == null || API_KEY.isBlank()){
        System.out.println("Erro: variável de ambiente SERPAPI_KEY não configurada.");
            return;
    }
    Scanner scanner = new  Scanner(System.in);

    System.out.println("Título do livro: ");
    String titulo = scanner.nextLine().trim();

    System.out.println("Autor: ");
    String autor = scanner.nextLine().trim();

    try{
        String json = buscarNaApi(titulo, autor);
        List<OfertaLivro> ofertas = filtrarEConverter(json);

        if (ofertas.isEmpty()){
            System.out.println("nenhuma oferta encontrada. ");
            return ;
        }


        ofertas.sort(Comparator.comparing(o -> o.preco));

            System.out.println("\n=== OFERTAS ONLINE (MENOR PARA MAIOR) ===");
            for (OfertaLivro oferta : ofertas) {
                System.out.printf("%-22s | R$ %7.2f | %s%n", oferta.loja, oferta.preco, oferta.titulo);
                System.out.println("   Link: " + oferta.link);
                System.out.println("-".repeat(75));
            }

    }

    catch (Exception e) {
            System.out.println("Erro ao buscar ofertas: " + e.getMessage());
        } finally {
            scanner.close();
        }
}

private static String buscarNaApi(String titulo, String autor) throws Exception {
        String termoBusca = "livro " + titulo + " " + autor;
        String queryCodificada = URLEncoder.encode(termoBusca, StandardCharsets.UTF_8);

        String url = String.format(
                "https://serpapi.com/search.json?engine=google_shopping&q=%s&gl=br&hl=pt&api_key=%s",
                queryCodificada,
                API_KEY
        );

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("API retornou status HTTP " + response.statusCode());
        }

        return response.body();
    }
private static List<OfertaLivro> filtrarEConverter(String jsonBody) {
        List<OfertaLivro> lista = new ArrayList<>();

        int inicioResultados = jsonBody.indexOf("\"shopping_results\":");
        if (inicioResultados == -1) {
            return lista;
        }

        String trecho = jsonBody.substring(inicioResultados);
        String[] blocos = trecho.split("\\{\\s*\"position\"");

        for (int i = 1; i < blocos.length; i++) {
            String bloco = blocos[i];

            String tituloProduto = extrairTextoJson(bloco, "title");
            String loja = extrairTextoJson(bloco, "source");
            String link = extrairTextoJson(bloco, "link");
            String precoStr = extrairNumeroJson(bloco, "extracted_price");


            if (precoStr == null || link == null) {
                continue;

            }

            if (tituloProduto != null) {
                String tituloLower = tituloProduto.toLowerCase();
                if (tituloLower.contains("ebook") || tituloLower.contains("e-book") || tituloLower.contains("kindle")) {
                    continue;
                }
            }

            try {
                BigDecimal preco = new BigDecimal(precoStr);
                lista.add(new OfertaLivro(
                        loja != null ? loja : "Loja desconhecida",
                        tituloProduto != null ? tituloProduto : "",
                        preco,
                        link
));
            } 
            
            catch (NumberFormatException e) {
                // Ignora se o preço não for um número válido
            }
        }

        return lista;
    }

    private static String extrairTextoJson(String texto, String chave) {
        Pattern pattern = Pattern.compile("\"" + chave + "\"\\s*:\\s*\"([^\"]*)\"");
        Matcher matcher = pattern.matcher(texto);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String extrairNumeroJson(String texto, String chave) {
        Pattern pattern = Pattern.compile("\"" + chave + "\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
        Matcher matcher = pattern.matcher(texto);
        return matcher.find() ? matcher.group(1) : null;
    }
        

}

