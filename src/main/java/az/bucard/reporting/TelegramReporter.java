package az.bucard.reporting;

import az.bucard.config.Config;
import az.bucard.utils.Sanitizer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class TelegramReporter {
    private final HttpClient httpClient;

    public TelegramReporter() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public void send(String htmlMessage) {
        String token = Config.telegramBotToken();
        String chatId = Config.telegramChatId();
        if (token == null || token.isBlank() || chatId == null || chatId.isBlank()) {
            System.out.println("ℹ️ Telegram bildirişi ötürüldü: TELEGRAM_BOT_TOKEN və ya TELEGRAM_CHAT_ID təyin edilməyib.");
            return;
        }
        token = token.trim();
        chatId = chatId.trim();

        String safeHtml = truncateForTelegram(htmlMessage, 3900);
        String body = "chat_id=" + encode(chatId) + "&parse_mode=HTML&text=" + encode(safeHtml);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                markTelegramSent();
                System.out.println("✅ Telegram hesabatı uğurla göndərildi!");
                return;
            }
            System.err.println("❌ Telegram API HTTP " + response.statusCode() + ": "
                    + Sanitizer.sanitizeErrorMessage(response.body()));

            if (response.statusCode() == 400) {
                String plainText = stripHtmlTags(safeHtml);
                String fallbackBody = "chat_id=" + encode(chatId) + "&text=" + encode(plainText);
                HttpRequest fallbackReq = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(fallbackBody))
                        .build();
                HttpResponse<String> fallbackResp = httpClient.send(fallbackReq, HttpResponse.BodyHandlers.ofString());
                if (fallbackResp.statusCode() >= 200 && fallbackResp.statusCode() < 300) {
                    markTelegramSent();
                    System.out.println("✅ Telegram hesabatı plain-text olaraq göndərildi!");
                } else {
                    System.err.println("❌ Telegram plain-text fallback HTTP " + fallbackResp.statusCode() + ": "
                            + Sanitizer.sanitizeErrorMessage(fallbackResp.body()));
                }
            }
        } catch (IOException e) {
            System.err.println("Warning: Could not send Telegram test summary: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Warning: Telegram report was interrupted");
        }
    }

    private static void markTelegramSent() {
        try {
            Path marker = Path.of("target", "telegram_sent.ok");
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "ok");
        } catch (Exception ignored) {
        }
    }

    private static String truncateForTelegram(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        String cut = text.substring(0, maxLen);
        int lastOpen = cut.lastIndexOf('<');
        int lastClose = cut.lastIndexOf('>');
        if (lastOpen > lastClose) {
            cut = cut.substring(0, lastOpen);
        }
        return cut + "\n...";
    }

    private static String stripHtmlTags(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("<[^>]+>", "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"");
    }

    public void sendPhoto(Path photoPath, String caption) {
        String token = Config.telegramBotToken();
        String chatId = Config.telegramChatId();
        if (token == null || token.isBlank() || chatId == null || chatId.isBlank()) {
            return;
        }
        if (photoPath == null || !Files.exists(photoPath)) {
            return;
        }

        try {
            String boundary = "===TelegramBoundary" + System.currentTimeMillis() + "===";
            byte[] fileBytes = Files.readAllBytes(photoPath);
            String filename = photoPath.getFileName().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            // field: chat_id
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write((chatId + "\r\n").getBytes(StandardCharsets.UTF_8));

            // field: parse_mode
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"parse_mode\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("HTML\r\n").getBytes(StandardCharsets.UTF_8));

            // field: caption
            if (caption != null && !caption.isBlank()) {
                baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                baos.write(("Content-Disposition: form-data; name=\"caption\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                baos.write((caption + "\r\n").getBytes(StandardCharsets.UTF_8));
            }

            // field: photo
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"photo\"; filename=\"" + filename + "\"\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(fileBytes);
            baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.telegram.org/bot" + token + "/sendPhoto"))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                System.err.println("Warning: Telegram sendPhoto returned HTTP " + response.statusCode() + ": "
                        + Sanitizer.sanitizeErrorMessage(response.body()));
            }
        } catch (Exception e) {
            System.err.println("Warning: Could not send Telegram photo: " + e.getMessage());
        }
    }

    public void sendDocument(Path docPath, String filename, String caption) {
        String token = Config.telegramBotToken();
        String chatId = Config.telegramChatId();
        if (token == null || token.isBlank() || chatId == null || chatId.isBlank()) {
            return;
        }
        token = token.trim();
        chatId = chatId.trim();
        if (docPath == null || !Files.exists(docPath)) {
            return;
        }

        try {
            String boundary = "===TelegramDocBoundary" + System.currentTimeMillis() + "===";
            byte[] fileBytes = Files.readAllBytes(docPath);
            String docName = (filename != null && !filename.isBlank()) ? filename : docPath.getFileName().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            // field: chat_id
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write((chatId + "\r\n").getBytes(StandardCharsets.UTF_8));

            // field: parse_mode
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"parse_mode\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("HTML\r\n").getBytes(StandardCharsets.UTF_8));

            // field: caption
            if (caption != null && !caption.isBlank()) {
                baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                baos.write(("Content-Disposition: form-data; name=\"caption\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                baos.write((caption + "\r\n").getBytes(StandardCharsets.UTF_8));
            }

            // field: document
            baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Disposition: form-data; name=\"document\"; filename=\"" + docName + "\"\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(("Content-Type: text/html\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            baos.write(fileBytes);
            baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.telegram.org/bot" + token + "/sendDocument"))
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                System.err.println("Warning: Telegram sendDocument returned HTTP " + response.statusCode() + ": "
                        + Sanitizer.sanitizeErrorMessage(response.body()));
            }
        } catch (Exception e) {
            System.err.println("Warning: Could not send Telegram document: " + e.getMessage());
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
