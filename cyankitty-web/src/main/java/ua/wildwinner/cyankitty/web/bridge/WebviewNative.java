package ua.wildwinner.cyankitty.web.bridge;

import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.ptr.PointerByReference;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/**
 * JNA interface to the native webview library.
 * Mirrors the webview C API (https://github.com/webview/webview).
 *
 * The native DLLs are extracted from the JAR resources and loaded via JNA.
 * This wrapper targets Java 8 (class version 52).
 */
public interface WebviewNative extends Library {

    // Loaded instance
    WebviewNative N = NativeLoader.load();

    long   webview_create(boolean debug, PointerByReference window);
    void   webview_destroy(long pointer);
    void   webview_run(long pointer);
    void   webview_terminate(long pointer);
    void   webview_dispatch(long pointer, DispatchCallback fn, long arg);
    long   webview_get_window(long pointer);
    long   webview_get_native_handle(long pointer, int kind); // kind: 0=UI_WINDOW, 1=UI_WIDGET, 2=BROWSER_CONTROLLER
    void   webview_set_title(long pointer, String title);
    void   webview_set_size(long pointer, int width, int height, int hints);
    void   webview_navigate(long pointer, String url);
    int    webview_set_html(long pointer, String html);
    void   webview_init(long pointer, String js);
    void   webview_eval(long pointer, String js);
    int    webview_bind(long pointer, String name, BindCallback fn, long arg);
    int    webview_unbind(long pointer, String name);
    int    webview_return(long pointer, String id, int status, String result);

    interface DispatchCallback extends Callback {
        void callback(long pointer, long arg);
    }

    interface BindCallback extends Callback {
        /** @param id  UUID string identifying this call — pass to webview_return */
        void callback(String id, String req, long arg);
    }

    class NativeLoader {
        /** Changes with the libraries: the ones already unpacked are not written over. */
        private static final String VERSION = "1";

        static WebviewNative load() {
            extractAndLoad();
            // Force UTF-8 encoding for all String↔char* conversions.
            // The webview C library uses widen_string(CP_UTF8) internally, so it expects
            // UTF-8 input. Without this option JNA uses the system charset (e.g. Windows-1251),
            // which causes widen_string to return an empty string for non-ASCII content.
            Map<String, Object> options = new HashMap<>();
            options.put(Library.OPTION_STRING_ENCODING, "UTF-8");
            return Native.load("webview", WebviewNative.class, options);
        }

        private static void extractAndLoad() {
            // Extract webview.dll and WebView2Loader.dll to a temp directory
            String[] resources = {
                "WebView2Loader.dll",
                "webview.dll"
            };

            File tmpDir = new File(System.getProperty("java.io.tmpdir"), "cyankitty_webview_" + VERSION);
            tmpDir.mkdirs();

            // Set JNA library path so it finds webview.dll in our temp dir
            String existingPath = System.getProperty("jna.library.path", "");
            String tmpPath = tmpDir.getAbsolutePath();
            if (!existingPath.contains(tmpPath)) {
                System.setProperty("jna.library.path",
                        existingPath.isEmpty() ? tmpPath : existingPath + File.pathSeparator + tmpPath);
            }

            for (String resource : resources) {
                String fileName = resource.substring(resource.lastIndexOf('/') + 1);
                File outFile = new File(tmpDir, fileName);
                if (!outFile.exists()) {
                    try (InputStream in = WebviewNative.class.getResourceAsStream(resource)) {
                        if (in != null) {
                            Files.copy(in, outFile.toPath());
                        }
                    } catch (IOException e) {
                        throw new RuntimeException("Failed to extract " + resource, e);
                    }
                }
            }
        }
    }
}
