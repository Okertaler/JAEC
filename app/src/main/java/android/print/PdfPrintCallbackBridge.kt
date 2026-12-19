package android.print

/**
 * Bridge for [PrintDocumentAdapter] result callbacks.
 *
 * The no-arg constructors of [PrintDocumentAdapter.LayoutResultCallback] and
 * [PrintDocumentAdapter.WriteResultCallback] are package-private in the Android
 * framework, so they can only be subclassed from within the `android.print`
 * package. These factory functions let code in other packages (e.g.
 * `com.mailchat.util.PdfExportHelper`) create the callbacks without that
 * restriction. The `onLayout` / `onWrite` methods themselves are public.
 */
object PdfPrintCallbackBridge {

    /**
     * Creates a [PrintDocumentAdapter.LayoutResultCallback] that forwards to the
     * given lambdas.
     */
    @JvmStatic
    fun layoutCallback(
        onFinished: (PrintDocumentInfo?, Boolean) -> Unit,
        onFailed: (CharSequence?) -> Unit,
        onCancelled: () -> Unit
    ): PrintDocumentAdapter.LayoutResultCallback =
        object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                onFinished(info, changed)
            }

            override fun onLayoutFailed(error: CharSequence?) {
                onFailed(error)
            }

            override fun onLayoutCancelled() {
                onCancelled()
            }
        }

    /**
     * Creates a [PrintDocumentAdapter.WriteResultCallback] that forwards to the
     * given lambdas.
     */
    @JvmStatic
    fun writeCallback(
        onFinished: (Array<out PageRange>) -> Unit,
        onFailed: (CharSequence?) -> Unit,
        onCancelled: () -> Unit
    ): PrintDocumentAdapter.WriteResultCallback =
        object : PrintDocumentAdapter.WriteResultCallback() {
            override fun onWriteFinished(pages: Array<out PageRange>) {
                onFinished(pages)
            }

            override fun onWriteFailed(error: CharSequence?) {
                onFailed(error)
            }

            override fun onWriteCancelled() {
                onCancelled()
            }
        }
}