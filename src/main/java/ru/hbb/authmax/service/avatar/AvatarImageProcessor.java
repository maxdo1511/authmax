package ru.hbb.authmax.service.avatar;

import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Component;
import ru.hbb.authmax.config.AvatarProperties;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Turns an arbitrary uploaded image into the stored avatar. When crop is enabled: takes the
 * largest centered square and scales it to the configured size in the configured format.
 * When disabled: returns the original bytes untouched (format sniffed from the header).
 */
@Component
@RequiredArgsConstructor
public class AvatarImageProcessor {

    private final AvatarProperties properties;

    public ProcessedImage process(byte[] input) {
        String format = sniff(input);
        if (!properties.getCrop().isEnabled()) {
            if (format == null) {
                throw new IllegalArgumentException("Unrecognized image format");
            }
            return new ProcessedImage(input, contentTypeFor(format), format);
        }

        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(input));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read image", e);
        }
        if (image == null) {
            throw new IllegalArgumentException("Unrecognized or undecodable image");
        }

        BufferedImage square = centerSquare(image);
        String outFormat = properties.getCrop().getOutputFormat().toLowerCase();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Thumbnails.of(square)
                    .size(properties.getCrop().getWidth(), properties.getCrop().getHeight())
                    .outputFormat(outFormat)
                    .toOutputStream(out);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to process image", e);
        }
        return new ProcessedImage(out.toByteArray(), contentTypeFor(outFormat), outFormat);
    }

    private BufferedImage centerSquare(BufferedImage image) {
        int side = Math.min(image.getWidth(), image.getHeight());
        int x = (image.getWidth() - side) / 2;
        int y = (image.getHeight() - side) / 2;
        return image.getSubimage(x, y, side, side);
    }

    /** Detect format from magic bytes. Returns {@code png|jpeg|gif|webp} or null. */
    public String sniff(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpeg";
        }
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "gif";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private String contentTypeFor(String format) {
        return "image/" + ("jpg".equals(format) ? "jpeg" : format);
    }
}
