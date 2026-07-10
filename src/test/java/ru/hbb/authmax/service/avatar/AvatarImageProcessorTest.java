package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvatarImageProcessorTest {

    private final AvatarImageProcessor processor = new AvatarImageProcessor(new AvatarProperties());

    private byte[] png(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void cropsLandscapeToSquare512Png() throws IOException {
        ProcessedImage result = processor.process(png(1000, 400));
        BufferedImage decoded = ImageIO.read(new java.io.ByteArrayInputStream(result.bytes()));
        assertThat(decoded.getWidth()).isEqualTo(512);
        assertThat(decoded.getHeight()).isEqualTo(512);
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.extension()).isEqualTo("png");
    }

    @Test
    void passesThroughWhenCropDisabled() throws IOException {
        AvatarProperties props = new AvatarProperties();
        props.getCrop().setEnabled(false);
        AvatarImageProcessor passthrough = new AvatarImageProcessor(props);
        byte[] original = png(300, 700);

        ProcessedImage result = passthrough.process(original);

        assertThat(result.bytes()).isEqualTo(original);
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.extension()).isEqualTo("png");
    }

    @Test
    void rejectsNonImageBytes() {
        assertThatThrownBy(() -> processor.process("not an image".getBytes()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
