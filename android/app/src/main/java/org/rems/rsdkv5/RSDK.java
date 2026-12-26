package org.rems.rsdkv5;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import org.libsdl.app.SDLActivity;

import java.io.File;

public class RSDK extends SDLActivity {

    private static final int MANAGE_STORAGE_REQUEST_CODE = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivityForResult(intent, MANAGE_STORAGE_REQUEST_CODE);
                } catch (Exception e) {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    startActivityForResult(intent, MANAGE_STORAGE_REQUEST_CODE);
                }
                return;
            }
        }
        setupGameFolder();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MANAGE_STORAGE_REQUEST_CODE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
                setupGameFolder();
            } else {
                Toast.makeText(this, "Permissão negada. Ative o acesso a todos os arquivos.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void setupGameFolder() {
        File gameDir = new File(Environment.getExternalStorageDirectory(), "RSDKv5");
        if (!gameDir.exists()) {
            gameDir.mkdirs();
        }
        setDataDirectory(gameDir.getAbsolutePath() + "/");
    }

    public static native void setDataDirectory(String path);

    @Override
    protected String[] getLibraries() {
        return new String[]{
            "SDL2",
            "RSDKv5"
        };
    }
}
