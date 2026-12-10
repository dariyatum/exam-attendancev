package com.exam.attendance.service;

import com.exam.attendance.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Stores explanation letters outside the web root under random names.
 * The file type is decided from the file's first bytes (not its name), and only PDF, JPEG, PNG and WEBP are accepted.
 */
@Service
public class FileStorageService {
    private final Path root;
    private final RulesService rules;

    public record Stored(String storedName, String contentType, long size, String sha256, String originalName) {}

    public FileStorageService(@Value("${app.upload-dir}") String dir, RulesService rules) throws IOException {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(root);
        this.rules = rules;
    }

    public Stored store(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("EMPTY_FILE", "The file is empty.");
        long max = rules.get().getMaxUploadMb() * 1024L * 1024L;
        if (file.getSize() > max) {
            throw ApiException.badRequest("FILE_TOO_LARGE", "The file is larger than " + rules.get().getMaxUploadMb() + " MB.");
        }
        try {
            byte[] data = file.getBytes();
            String type = detect(data);
            if (type == null) {
                throw ApiException.badRequest("UNSUPPORTED_FILE", "Only PDF, JPG, PNG or WEBP files are allowed.");
            }
            String ext = switch (type) {
                case "application/pdf" -> ".pdf";
                case "image/png" -> ".png";
                case "image/jpeg" -> ".jpg";
                default -> ".webp";
            };
            String name = UUID.randomUUID() + ext;
            Files.write(root.resolve(name), data, StandardOpenOption.CREATE_NEW);
            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
            return new Stored(name, type, data.length, sha, cleanName(file.getOriginalFilename(), ext));
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Could not save the file", e);
        }
    }

    public Resource load(String storedName) {
        Path p = root.resolve(storedName).normalize();
        if (!p.startsWith(root) || !Files.isRegularFile(p)) throw ApiException.notFound("File not found.");
        return new FileSystemResource(p);
    }

    static String detect(byte[] b) {
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') return "application/pdf";
        if (b.length >= 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) return "image/png";
        if (b.length >= 3 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xD8 && (b[2] & 0xff) == 0xFF) return "image/jpeg";
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        return null;
    }

    private static String cleanName(String original, String ext) {
        String n = original == null ? "" : original.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"<>|:*?]", "_").trim();
        if (n.isEmpty()) n = "document" + ext;
        return n.length() > 200 ? n.substring(n.length() - 200) : n;
    }
}
