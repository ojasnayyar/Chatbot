import java.util.*;
import java.net.*;
import java.io.*;
import java.sql.*;

public class Bot {

    static final String GEMINI_API_KEY  = ""; 
    static final String WEATHER_API_KEY = "";

    // SQLite database location
    static final String DB_URL = "jdbc:sqlite:chat.db";

    public static void main(String[] args) throws Exception {

        createTable();  // create table one time

        Scanner sc = new Scanner(System.in);

        System.out.println("Welcom To the Smart ChatBot!");
        System.out.println("Type anything to chat.");
        System.out.println("Type 'exit' to quit.\n");

        while (true) {
            System.out.print("You: ");
            String userMsg = sc.nextLine();

            if (userMsg.equalsIgnoreCase("exit")) {
                System.out.println("Bot: Goodbye! 👋");
                break;
            }

            String botReply = processMessage(userMsg);

            saveChat(userMsg, botReply);  // Save to SQLite database

            System.out.println("Bot: " + botReply + "\n");
        }

        sc.close();
    }

    // -----------------------------------------------------------
    // DECISION LOGIC
    // -----------------------------------------------------------
    static String processMessage(String msg) {

        try {
            String lower = msg.toLowerCase();

            if (lower.contains("weather")) {
                String city = "Delhi";

                int idx = lower.indexOf("in ");
                if (idx != -1 && idx + 3 < msg.length()) {
                    city = msg.substring(idx + 3).trim();
                }

                return getWeather(city);
            }

            return getGeminiReply(msg);

        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    // -----------------------------------------------------------
    // GEMINI API
    // -----------------------------------------------------------
    static String getGeminiReply(String userText) {
        try {
            String apiURL =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key="
                + GEMINI_API_KEY;

            String requestBody =
                "{ \"contents\": [{ \"parts\": [{ \"text\": \"" + escape(userText) + "\" }] }] }";

            String response = sendPOST(apiURL, requestBody);

            if (response.contains("\"error\"")) {
                return "Gemini error";
            }

            String answer = extract(response, "\"text\": \"", "\"");

            if (answer.equals("N/A"))
                return "Couldn't parse reply";

            return answer.replace("\\n", "\n");

        } catch (Exception e) {
            return "Gemini error: " + e.getMessage();
        }
    }

    static String escape(String s) {
        return s.replace("\"", "\\\"");
    }

    // -----------------------------------------------------------
    // WEATHER API
    // -----------------------------------------------------------
    static String getWeather(String city) {
        try {
            String encodedCity = URLEncoder.encode(city, "UTF-8");

            String apiURL =
                "https://api.openweathermap.org/data/2.5/weather?q=" + encodedCity +
                "&appid=" + WEATHER_API_KEY + "&units=metric";

            String response = sendGET(apiURL);

            String temp = extract(response, "\"temp\":", ",");
            String desc = extract(response, "\"description\":\"", "\"");

            if (temp.equals("N/A"))
                return "Invalid City or API key";

            return "Weather in " + city + ": " + desc + ", " + temp + "°C";

        } catch (Exception e) {
            return "Weather error: " + e.getMessage();
        }
    }

    // -----------------------------------------------------------
    // SIMPLE JSON EXTRACTOR
    // -----------------------------------------------------------
    static String extract(String data, String startKey, String endKey) {
        try {
            int start = data.indexOf(startKey);
            if (start == -1) return "N/A";
            start += startKey.length();
            int end = data.indexOf(endKey, start);
            if (end == -1) return "N/A";
            return data.substring(start, end);
        } catch (Exception e) {
            return "N/A";
        }
    }

    // -----------------------------------------------------------
    // HTTP GET
    // -----------------------------------------------------------
    static String sendGET(String apiURL) throws Exception {
        URL url = new URL(apiURL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");

        BufferedReader br = new BufferedReader(
            new InputStreamReader(conn.getInputStream())
        );

        StringBuilder response = new StringBuilder();
        String line;

        while ((line = br.readLine()) != null)
            response.append(line);

        br.close();
        return response.toString();
    }

    // -----------------------------------------------------------
    // HTTP POST (Gemini)
    // -----------------------------------------------------------
    static String sendPOST(String apiURL, String jsonBody) throws Exception {
        URL url = new URL(apiURL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();

        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        OutputStream os = conn.getOutputStream();
        os.write(jsonBody.getBytes());
        os.close();

        BufferedReader br = new BufferedReader(
            new InputStreamReader(conn.getInputStream())
        );

        StringBuilder response = new StringBuilder();
        String line;

        while ((line = br.readLine()) != null)
            response.append(line);

        br.close();
        return response.toString();
    }

    // -----------------------------------------------------------
    // VERY SIMPLE SQLITE DATABASE FUNCTIONS
    // -----------------------------------------------------------
   static void createTable() {
    try {
        Class.forName("org.sqlite.JDBC");  // LOAD DRIVER

        Connection con = DriverManager.getConnection(DB_URL);
        Statement st = con.createStatement();

        String sql = "CREATE TABLE IF NOT EXISTS history(" +
                     "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                     "user_msg TEXT," +
                     "bot_msg TEXT," +
                     "time TIMESTAMP DEFAULT CURRENT_TIMESTAMP);";

        st.execute(sql);
        con.close();

    } catch (Exception e) {
        System.out.println("DB Error: " + e.getMessage());
    }
}

static void saveChat(String user, String bot) {
    try {
        Class.forName("org.sqlite.JDBC");  // LOAD DRIVER

        Connection con = DriverManager.getConnection(DB_URL);

        String sql = "INSERT INTO history(user_msg, bot_msg) VALUES (?, ?)";
        PreparedStatement pst = con.prepareStatement(sql);

        pst.setString(1, user);
        pst.setString(2, bot);

        pst.executeUpdate();
        con.close();

    } catch (Exception e) {
        System.out.println("Save Error: " + e.getMessage());
    }
}

    }