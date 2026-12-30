package com.example.mcpemodimporter;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private static final String ASSET_NAME = "Infinite Damage [Achievements Friendly].mcpack";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView statusText = findViewById(R.id.statusText);
        Button importButton = findViewById(R.id.importButton);

        importButton.setOnClickListener(v -> importMod(statusText));
    }

    private void importMod(TextView statusText) {
        try {
            File outFile = new File(getCacheDir(), "Infinite_Damage_Achievements_Friendly.mcpack");
            copyAssetToFile(ASSET_NAME, outFile);

            Uri uri = FileProvider.getUriForFile(
                    this,
                    BuildConfig.APPLICATION_ID + ".fileprovider",
                    outFile
            );

            Intent openIntent = new Intent(Intent.ACTION_VIEW);
            openIntent.setDataAndType(uri, "application/octet-stream");
            openIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            openIntent.putExtra(Intent.EXTRA_STREAM, uri);
            openIntent.setPackage("com.mojang.minecraftpe");

            try {
                startActivity(openIntent);
                statusText.setText("Minecraft খুলছে...");
            } catch (ActivityNotFoundException e) {
                openIntent.setPackage(null);
                try {
                    startActivity(Intent.createChooser(openIntent, "Open mod with"));
                    statusText.setText("Minecraft পাওয়া যায়নি, chooser খুলেছে");
                } catch (ActivityNotFoundException ex) {
                    statusText.setText("Open করার app পাওয়া যায়নি");
                    Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            statusText.setText("Error: " + e.getMessage());
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void copyAssetToFile(String assetName, File outFile) throws Exception {
        try (InputStream in = getAssets().open(assetName);
             OutputStream out = new FileOutputStream(outFile, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        }
    }
}
