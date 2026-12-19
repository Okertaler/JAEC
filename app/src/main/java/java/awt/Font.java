package java.awt;

/**
 * Stub to satisfy OpenPDF/iText references on Android.
 *
 * {@code com.lowagie.text.pdf.PdfDocument} references {@code java.awt.Font}.
 * Android has no {@code java.awt} package, so the reference must resolve to a stub
 * class (see {@code java.awt.Color}). The PDF encryption path never invokes any
 * method on it; existence is enough.
 */
public class Font {
}