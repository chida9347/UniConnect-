package com.uniconnect.storage;

import com.uniconnect.exception.BadRequestException;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Locale;

/** A first-line signature check. Files still require scanning in production. */
public final class UploadSignatures {
    private UploadSignatures() {}

    public static void requireMatch(MultipartFile file, String extension) {
        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(4096);
        } catch (IOException exception) {
            throw new BadRequestException("Could not read the uploaded file");
        }
        String prefix = HexFormat.of().formatHex(header, 0, Math.min(header.length, 12));
        boolean valid = switch (extension.toLowerCase(Locale.ROOT)) {
            case "png" -> prefix.startsWith("89504e470d0a1a0a");
            case "jpg", "jpeg" -> prefix.startsWith("ffd8ff");
            case "gif" -> prefix.startsWith("474946383761") || prefix.startsWith("474946383961");
            case "webp" -> prefix.length() >= 24 && prefix.startsWith("52494646")
                    && prefix.substring(16, 24).equals("57454250");
            case "pdf" -> prefix.startsWith("255044462d");
            case "doc", "ppt", "xls" -> prefix.startsWith("d0cf11e0a1b11ae1");
            case "docx", "pptx", "xlsx" -> prefix.startsWith("504b0304");
            case "txt" -> isText(header);
            default -> false;
        };
        if (!valid) throw new BadRequestException("File contents do not match the selected file type");
    }

    private static boolean isText(byte[] bytes) {
        for (byte value : bytes) {
            int b = value & 0xff;
            if (b < 32 && b != 9 && b != 10 && b != 13 && b != 12) return false;
        }
        return bytes.length > 0;
    }
}
