package com.demo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/** 图形验证码（FR-04）：4 位字符，只能用一次，5 分钟内有效。 */
public class CaptchaService {

    static final int WIDTH = 120;
    static final int HEIGHT = 40;

    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // 不含 0、O、1、I
    private static final int LENGTH = 4;
    private static final Duration VALID_TIME = Duration.ofMinutes(5);

    private final Map<String, Entry> pending = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    CaptchaService(Clock clock) {
        this.clock = clock;
    }

    public Captcha create() {
        Instant now = clock.instant();
        pending.values().removeIf(e -> !now.isBefore(e.expiresAt)); // 顺手清掉过期的
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            text.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        String id = UUID.randomUUID().toString();
        pending.put(id, new Entry(text.toString(), now.plus(VALID_TIME)));
        return new Captcha(id, draw(text.toString()));
    }

    /** 校验并作废：无论对错，一个验证码只能用一次（AC4.3）。 */
    boolean verify(String id, String answer) {
        Entry entry = id == null ? null : pending.remove(id);
        return entry != null && clock.instant().isBefore(entry.expiresAt)
                && entry.text.equalsIgnoreCase(answer);
    }

    /** 仅供测试读取答案。 */
    String answerOf(String id) {
        return pending.get(id).text;
    }

    private byte[] draw(String text) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(Color.LIGHT_GRAY);
        for (int i = 0; i < 8; i++) {
            g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT), random.nextInt(WIDTH), random.nextInt(HEIGHT));
        }
        g.setColor(Color.DARK_GRAY);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
        for (int i = 0; i < text.length(); i++) {
            g.drawString(text.substring(i, i + 1), 12 + i * 26, 26 + random.nextInt(8));
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** 发给用户的部分：编号和图片，不含答案。 */
    public static final class Captcha {
        private final String id;
        private final byte[] png;

        private Captcha(String id, byte[] png) {
            this.id = id;
            this.png = png;
        }

        public String getId() {
            return id;
        }

        public byte[] getPng() {
            return png;
        }
    }

    private static final class Entry {
        private final String text;
        private final Instant expiresAt;

        private Entry(String text, Instant expiresAt) {
            this.text = text;
            this.expiresAt = expiresAt;
        }
    }
}
