package java.awt.geom;

/**
 * Stub to satisfy OpenPDF/iText references on Android.
 *
 * {@code com.lowagie.text.pdf.PdfStamperImp} references {@code java.awt.geom.AffineTransform}
 * (in {@code addComments}/{@code flatFields}). Android has no {@code java.awt.geom} package,
 * so the reference must resolve to a stub class (see {@code java.awt.Color}). The PDF
 * encryption path never invokes any method on it; existence is enough.
 */
public class AffineTransform {
}
