# ProGuard rules for TuxTerm.
# Keep the JavaScript bridge methods (they are called from WebView by name).
-keepclassmembers class com.pitocoofc.tuxterm.TerminalActivity$JsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
