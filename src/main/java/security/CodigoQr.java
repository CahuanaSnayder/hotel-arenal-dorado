package security;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/** Genera códigos QR sin depender de servicios externos: SVG para la web e imagen para Swing. */
public final class CodigoQr {

    private CodigoQr() {
    }

    /** Imagen en blanco y negro para la app de escritorio; {@code escala} = píxeles por módulo del QR. */
    public static BufferedImage comoImagen(String contenido, int escala) {
        BitMatrix m = matriz(contenido);
        BufferedImage imagen = new BufferedImage(m.getWidth() * escala, m.getHeight() * escala,
                BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < imagen.getHeight(); y++) {
            for (int x = 0; x < imagen.getWidth(); x++) {
                imagen.setRGB(x, y, m.get(x / escala, y / escala) ? 0x000000 : 0xFFFFFF);
            }
        }
        return imagen;
    }

    private static BitMatrix matriz(String contenido) {
        try {
            return new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
        } catch (WriterException e) {
            throw new IllegalStateException("No se pudo generar el código QR.", e);
        }
    }

    public static String comoDataUri(String contenido) {
        BitMatrix m = matriz(contenido);
        StringBuilder svg = new StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 ")
                .append(m.getWidth()).append(' ').append(m.getHeight())
                .append("' shape-rendering='crispEdges'><rect width='100%' height='100%' fill='#fff'/><path d='");
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                if (m.get(x, y)) {
                    svg.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
        }
        svg.append("' fill='#000'/></svg>");
        return "data:image/svg+xml;base64,"
                + Base64.getEncoder().encodeToString(svg.toString().getBytes(StandardCharsets.UTF_8));
    }
}
