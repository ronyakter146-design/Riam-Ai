package com.riam.test;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(60, 60, 60, 60);
        TextView title = new TextView(this);
        title.setText("test");
        title.setTextSize(40);
        title.setGravity(Gravity.CENTER);
        Button button = new Button(this);
        button.setText("Mod install koro");
        button.setOnClickListener(v -> install());
        box.addView(title);
        box.addView(button);
        setContentView(box);
    }

    private void install() {
        Uri uri = Uri.parse("content://com.riam.test2.mod/Infinite_Damage.mcpack");
        Intent view = new Intent(Intent.ACTION_VIEW);
        view.setDataAndType(uri, "application/octet-stream");
        view.setClipData(ClipData.newRawUri("mod", uri));
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        view.setPackage("com.mojang.minecraftpe");
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            view.setPackage(null);
            try {
                startActivity(Intent.createChooser(view, "Minecraft select koro"));
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(this, "Minecraft pawa jayni", Toast.LENGTH_LONG).show();
            }
        }
    }
}
