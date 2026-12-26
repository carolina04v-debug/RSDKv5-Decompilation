package org.rems.rsdkv5;

import static android.os.Build.VERSION.SDK_INT;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Stack;

import com.google.androidgamesdk.GameActivity;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public class RSDK extends GameActivity {
    static {
        System.loadLibrary("c++_shared");
        System.loadLibrary("RetroEngine");
    }

    private static File baseDir = null;
    private static OutputStream log = null;
    private LoadingIcon loadingIcon;

    public int pixWidth;
    public int pixHeight;

    public void setPixSize(int width, int height) {
        pixWidth = width;
        pixHeight = height;
    }

    private void hideSystemUI() {
        if (SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        View decorView = getWindow().getDecorView();
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), decorView);
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.hide(WindowInsetsCompat.Type.displayCutout());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
            Toast.makeText(this, "Ative 'Permitir acesso para gerenciar todos os arquivos' e abra o jogo novamente.", Toast.LENGTH_LONG).show();
        }

        baseDir = new File(Environment.getExternalStorageDirectory(), "RSDKv5");
        if (!baseDir.exists()) {
            baseDir.mkdirs();
        }

        try {
            File logFile = new File(baseDir, "log.txt");
            if (log == null) {
                log = new FileOutputStream(logFile, true);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        hideSystemUI();
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        loadingIcon = new LoadingIcon(this, this);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onCreateSurfaceView() {
        this.mSurfaceView = new GameActivity.InputEnabledSurfaceView(this);
        FrameLayout frameLayout = new FrameLayout(this);
        this.contentViewId = ViewCompat.generateViewId();
        frameLayout.setId(this.contentViewId);
        frameLayout.addView(this.mSurfaceView);
        frameLayout.addView(loadingIcon);
        this.setContentView(frameLayout);
        frameLayout.requestFocus();
        this.mSurfaceView.getHolder().addCallback(this);
        ViewCompat.setOnApplyWindowInsetsListener(this.mSurfaceView, this);
    }

    @Override
    protected void onDestroy() {
        setResult(RESULT_OK);
        try {
            if (log != null) log.close();
        } catch (Exception e) {
        }
        finishActivity(RESULT_OK);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        hideSystemUI();
        super.onResume();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int pointerCount = event.getPointerCount();
        int action = event.getActionMasked();
        int i = -1;

        switch (action) {
            case MotionEvent.ACTION_MOVE:
                for (i = 0; i < pointerCount; i++) {
                    int finger = event.getPointerId(i);
                    float x = event.getX(i) / mSurfaceView.getWidth();
                    float y = event.getY(i) / mSurfaceView.getHeight();
                    nativeOnTouch(finger, action, x, y);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_DOWN:
                i = 0;
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (i == -1) i = event.getActionIndex();
                int finger = event.getPointerId(i);
                float x = event.getX(i) / mSurfaceView.getWidth();
                float y = event.getY(i) / mSurfaceView.getHeight();
                nativeOnTouch(finger, action, x, y);
            }
                break;
            case MotionEvent.ACTION_CANCEL:
                for (i = 0; i < pointerCount; i++) {
                    int finger = event.getPointerId(i);
                    float x = event.getX(i) / mSurfaceView.getWidth();
                    float y = event.getY(i) / mSurfaceView.getHeight();
                    nativeOnTouch(finger, MotionEvent.ACTION_UP, x, y);
                }
                break;
            default:
                break;
        }
        return true;
    }

    public void setLoadingIcon(byte[] waitSpinner) throws IOException {
        loadingIcon.loadAnimationFiles(waitSpinner);
    }

    public static native byte[] nativeLoadFile(String file);
    public static native void nativeOnTouch(int fingerID, int action, float x, float y);

    public int getFD(byte[] file, byte mode) {
        String filepath = new String(file);
        File target = new File(baseDir, filepath);
        int pfdMode;
        switch (mode) {
            case 'a':
                pfdMode = ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_APPEND;
                break;
            case 'r':
                pfdMode = ParcelFileDescriptor.MODE_READ_ONLY;
                break;
            default:
                pfdMode = ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE;
                break;
        }
        try {
            if (pfdMode != ParcelFileDescriptor.MODE_READ_ONLY && target.getParentFile() != null) {
                target.getParentFile().mkdirs();
            }
            ParcelFileDescriptor pfd = ParcelFileDescriptor.open(target, pfdMode);
            return pfd.detachFd();
        } catch (Exception e) {
            return 0;
        }
    }

    public void writeLog(byte[] array, int as) {
        Log.println(as, "RSDKv5", new String(array));
        try {
            if (log != null) {
                log.write(array);
                log.flush();
            }
        } catch (Exception e) {
        }
    }

    public boolean fsExists(byte[] path) {
        return new File(baseDir, new String(path)).exists();
    }

    public boolean fsIsDir(byte[] path) {
        return new File(baseDir, new String(path)).isDirectory();
    }

    public String[] fsDirIter(byte[] path) {
        File dir = new File(baseDir, new String(path));
        if (!dir.isDirectory()) return new String[0];
        List<String> out = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    out.add(new String(path) + "/" + file.getName());
                }
            }
        }
        return out.toArray(new String[0]);
    }

    static class FileIterator {
        static HashMap<String, FileIterator> iterators = new HashMap<>();
        Stack<File> stack = new Stack<>();
        String basePath;

        public FileIterator(File root, String relPath) {
            this.basePath = root.getAbsolutePath();
            File start = new File(root, relPath);
            if (start.exists()) stack.push(start);
        }

        public static FileIterator get(File root, String relPath) {
            if (iterators.containsKey(relPath)) return iterators.get(relPath);
            FileIterator it = new FileIterator(root, relPath);
            iterators.put(relPath, it);
            return it;
        }

        public String next() {
            while (!stack.isEmpty()) {
                File curr = stack.pop();
                if (curr.isDirectory()) {
                    File[] children = curr.listFiles();
                    if (children != null) {
                        for (File c : children) stack.push(c);
                    }
                } else {
                    String full = curr.getAbsolutePath();
                    if (full.startsWith(basePath + "/")) {
                        return full.substring(basePath.length() + 1);
                    }
                }
            }
            return null;
        }
    }

    public String fsRecurseIter(byte[] path) {
        String rel = new String(path);
        FileIterator iter = FileIterator.get(baseDir, rel);
        String res = iter.next();
        if (res == null) {
            FileIterator.iterators.remove(rel);
        }
        return res;
    }

    public void showLoadingIcon() {
        loadingIcon.show();
    }

    public void hideLoadingIcon() {
        loadingIcon.hide();
    }
}
