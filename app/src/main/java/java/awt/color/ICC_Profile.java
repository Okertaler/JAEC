package java.awt.color;

/**
 * Stub to satisfy OpenPDF/iText references on Android.
 *
 * {@code com.lowagie.text.pdf.PdfWriter#setOutputIntents} references
 * {@code java.awt.color.ICC_Profile}. Android has no {@code java.awt.color} package,
 * so the reference must resolve to a stub class (see {@code java.awt.Color}). The
 * encryption path never invokes any method on it; existence is enough.
 */
public class ICC_Profile {
}
