package de.alex.firehome;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ApplicationInfo;
import android.widget.*;
import android.view.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    LinearLayout root;
    Handler handler = new Handler();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.BLACK);
        showHome();
    }

    private void showHome() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(35, 45, 35, 25);
        root.setBackgroundColor(Color.rgb(10, 18, 35));

        TextView clock = new TextView(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(48);
        clock.setTypeface(null, Typeface.BOLD);
        root.addView(clock);

        TextView date = new TextView(this);
        date.setTextColor(Color.LTGRAY);
        date.setTextSize(18);
        root.addView(date);

        Runnable updateClock = new Runnable() {
            @Override
            public void run() {
                Date now = new Date();
                clock.setText(new SimpleDateFormat("HH:mm", Locale.GERMANY).format(now));
                date.setText(new SimpleDateFormat("EEEE, dd. MMMM", Locale.GERMANY).format(now));
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(updateClock);

        TextView title = new TextView(this);
        title.setText("Deine Apps");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setPadding(0, 35, 0, 15);
        root.addView(title);

        ScrollView scroll = new ScrollView(this);
        LinearLayout apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.VERTICAL);

        PackageManager pm = getPackageManager();

        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);

        for (ApplicationInfo info : pm.getInstalledApplications(0)) {
            Intent launch = pm.getLaunchIntentForPackage(info.packageName);
            if (launch == null) continue;

            TextView app = new TextView(this);
            app.setText(pm.getApplicationLabel(info));
            app.setTextColor(Color.WHITE);
            app.setTextSize(20);
            app.setPadding(22, 18, 22, 18);
            app.setBackground(roundBackground());

            LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 85);
            params.setMargins(0, 0, 0, 12);
            apps.addView(app, params);

            app.setOnClickListener(v -> {
                Intent start = pm.getLaunchIntentForPackage(info.packageName);
                if (start != null) startActivity(start);
            });
        }

        scroll.addView(apps);
        root.addView(scroll, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);
    }

    private GradientDrawable roundBackground() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(35, 50, 75));
        bg.setCornerRadius(24);
        bg.setStroke(2, Color.rgb(90, 130, 180));
        return bg;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
