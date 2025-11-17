import java.io.PrintWriter;
import java.net.URI;
import java.net.http.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import org.json.JSONArray;
import org.json.JSONObject;

public class AvaServerStream {

    // -----------------------
    // SET YOUR API KEYS HERE
    // -----------------------
    private static final String OPENAI_API_KEY = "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";
    private static final String WEATHER_API_KEY = "3b390e6e971ce5215e4e724efc40f623"; // e.g., OpenWeatherMap

    // Message history for conversation memory
    private static final List<JSONObject> messageHistory = new ArrayList<>();

    // Ava personality
    private static final String AVA_PERSONALITY =
        "You are Ava, a friendly AI assistant who can answer any question, including coding, math, general knowledge, time, and weather. Be helpful, concise, and clear.";

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new java.net.InetSocketAddress(8080), 0);

        server.createContext("/ava-stream", (HttpExchange exchange) -> {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, 0);

            String query = java.net.URLDecoder.decode(
                    exchange.getRequestURI().getQuery().replaceFirst("query=", ""), "UTF-8"
            );

            PrintWriter out = new PrintWriter(exchange.getResponseBody(), true);

            try {
                // Handle special commands first (time/weather)
                if(query.toLowerCase().contains("time")) {
                    String timeStr = new SimpleDateFormat("HH:mm:ss").format(new Date());
                    out.println("data: Current time is " + timeStr);
                    out.println("data: [DONE]");
                } else if(query.toLowerCase().contains("weather")) {
                    String weatherInfo = getWeather(query); // dynamic city
                    out.println("data: " + weatherInfo);
                    out.println("data: [DONE]");
                } else {
                    streamGPT(query, out);
                }
            } catch(Exception e) {
                out.println("data: [ERROR] " + e.getMessage());
                out.println("data: [DONE]");
            } finally {
                out.close();
            }
        });

        System.out.println("Ava GPT-o3 streaming server running on port 8080...");
        server.start();
    }

    private static void streamGPT(String prompt, PrintWriter out) throws Exception {
        HttpClient client = HttpClient.newHttpClient();

        JSONArray messages = new JSONArray();
        // Personality
        JSONObject personalityMsg = new JSONObject();
        personalityMsg.put("role", "system");
        personalityMsg.put("content", AVA_PERSONALITY);
        messages.put(personalityMsg);
        // History
        for(JSONObject msg: messageHistory) messages.put(msg);
        // User input
        JSONObject userMsg = new JSONObject();
        userMsg.put("role","user");
        userMsg.put("content", prompt);
        messages.put(userMsg);
        messageHistory.add(userMsg);

        JSONObject requestBody = new JSONObject();
        requestBody.put("model", "gpt-3.5-turbo");
        requestBody.put("messages", messages);
        requestBody.put("stream", true);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .header("Authorization", "Bearer " + OPENAI_API_KEY)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();

        HttpResponse<java.io.InputStream> response =
                client.send(request, HttpResponse.BodyHandlers.ofInputStream());

        var reader = new java.io.BufferedReader(new java.io.InputStreamReader(response.body()));
        String line;
        String fullResponse = "";
        while((line = reader.readLine()) != null){
            if(line.startsWith("data: [DONE]")) break;
            if(line.startsWith("data:")){
                String data = line.substring(5).trim();
                out.println("data: " + data);
                out.flush();
            }
        }
        out.println("data: [DONE]");
        out.flush();
    }

    // -----------------------
    // Dynamic weather fetcher
    // -----------------------
    private static String getWeather(String query) {
        try {
            String city = extractCity(query);
            if(city == null) city = "New York"; // default city

            String url = "https://api.openweathermap.org/data/2.5/weather?q="
                    + city + "&appid=" + WEATHER_API_KEY + "&units=metric";

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject obj = new JSONObject(response.body());
            String desc = obj.getJSONArray("weather").getJSONObject(0).getString("description");
            double temp = obj.getJSONObject("main").getDouble("temp");
            return "Weather in " + city + ": " + desc + ", " + temp + "°C";
        } catch(Exception e) {
            return "Unable to fetch weather: " + e.getMessage();
        }
    }

    // Simple regex to extract city name after 'weather' keyword
    private static String extractCity(String query){
        Pattern pattern = Pattern.compile("weather in ([a-zA-Z ]+)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(query);
        if(matcher.find()) return matcher.group(1).trim();
        return null;
    }
}
