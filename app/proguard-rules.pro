# Minimal test rules
-keep class org.bouncycastle.** { *; }
-keep class org.openpgp.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn org.openpgp.**
-dontwarn com.google.ai.edge.litertlm.**
-dontwarn javax.mail.**
-dontwarn com.sun.mail.**
-dontwarn java.beans.Beans

# PDF export ("Save as PDF"):
# The PrintDocumentAdapter result-callback bridge MUST stay in the android.print package so it
# can call the framework's package-private LayoutResultCallback/WriteResultCallback constructors.
# R8 must not rename or move these classes out of that package.
-keep class android.print.PdfPrintCallbackBridge { *; }
-keep class android.print.PdfPrintCallbackBridge$* { *; }
# OpenPDF: keep the PDF API used by the export and silence warnings about its optional
# (unused) dependencies such as BouncyCastle / ICU4J.
-keep class com.lowagie.text.pdf.PdfReader { *; }
-keep class com.lowagie.text.pdf.PdfStamper { *; }
-keep class com.lowagie.text.pdf.PdfWriter { *; }
-dontwarn com.lowagie.**
