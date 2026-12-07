package com.roomix.api.util;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normaliza imágenes Base64 antes de guardarlas en la base de datos.
 * Las URLs externas y rutas locales se conservan sin cambios.
 */
public final class ImageCompression {

    private static final Pattern DATA_IMAGE = Pattern.compile(
            "^data:image/(jpeg|jpg|png);base64,(.+)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final int MAX_SIDE = 1280;
    private static final float JPEG_QUALITY = 0.78f;

    private ImageCompression() {
    }

    public static String compressIfDataImage(String value) {
        if (value == null || value.isBlank()) return value;

        Matcher matcher = DATA_IMAGE.matcher(value.trim());
        if (!matcher.matches()) return value;

        try {
            byte[] originalBytes = Base64.getDecoder().decode(matcher.group(2));
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(originalBytes));
            if (source == null) return value;

            double scale = Math.min(1d, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
            int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
            int height = Math.max(1, (int) Math.round(source.getHeight() * scale));

            BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = resized.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                        RenderingHints.VALUE_RENDER_SPEED);
                graphics.setColor(java.awt.Color.WHITE);
                graphics.fillRect(0, 0, width, height);
                graphics.drawImage(source, 0, 0, width, height, null);
            } finally {
                graphics.dispose();
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            try (var imageOutput = ImageIO.createImageOutputStream(output)) {
                writer.setOutput(imageOutput);
                var params = writer.getDefaultWriteParam();
                params.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                params.setCompressionQuality(JPEG_QUALITY);
                writer.write(null, new javax.imageio.IIOImage(resized, null, null), params);
            } finally {
                writer.dispose();
            }

            byte[] compressedBytes = output.toByteArray();
            // Nunca reemplazar una imagen por una versión más pesada.
            if (compressedBytes.length >= originalBytes.length) return value;
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(compressedBytes);
        } catch (IllegalArgumentException | IOException ignored) {
            // Si la imagen no es decodificable, se mantiene el comportamiento anterior.
            return value;
        }
    }
}
