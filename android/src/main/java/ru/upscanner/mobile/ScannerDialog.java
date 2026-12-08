package ru.upscanner.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.journeyapps.barcodescanner.BarcodeView;
import com.journeyapps.barcodescanner.CameraPreview;
import java.util.function.Consumer;

final class ScannerDialog extends Dialog {
    private final Activity activity;
    private final BarcodeView camera;
    private final Consumer<String> result;
    private final Consumer<String> error;
    private boolean delivered;
    private boolean torch;

    ScannerDialog(Activity activity, String theme, Consumer<String> result, Consumer<String> error) {
        super(activity);
        this.activity = activity;
        this.result = result;
        this.error = error;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        boolean dark = !"light".equals(theme);
        int surface = "amoled".equals(theme) ? Color.BLACK : Color.parseColor(dark ? "#1b2420" : "#ffffff");
        int text = Color.parseColor(dark ? "#ebefec" : "#202b27");
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(surface);
        background.setCornerRadius(dp(8));
        background.setStroke(dp(1), Color.parseColor(dark ? "#41534a" : "#cdd8d1"));
        panel.setBackground(background);
        panel.setClipToOutline(true);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(activity);
        title.setText("Сканирование");
        title.setTextSize(18);
        title.setTextColor(text);
        title.setGravity(Gravity.CENTER_VERTICAL);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button close = new Button(activity);
        close.setText("×");
        close.setTextSize(26);
        close.setTextColor(text);
        close.setContentDescription("Закрыть сканер");
        close.setBackgroundColor(Color.TRANSPARENT);
        close.setPadding(0, 0, 0, 0);
        close.setOnClickListener(v -> dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        panel.addView(header);

        FrameLayout preview = new FrameLayout(activity);
        preview.setBackgroundColor(Color.BLACK);
        camera = new BarcodeView(activity);
        camera.setUseTextureView(true);
        preview.addView(camera, new FrameLayout.LayoutParams(-1, -1));
        View outline = new View(activity);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(Color.TRANSPARENT);
        frame.setCornerRadius(dp(6));
        frame.setStroke(dp(2), Color.rgb(149, 223, 181));
        outline.setBackground(frame);
        FrameLayout.LayoutParams frameParams = new FrameLayout.LayoutParams(-1, -1);
        frameParams.setMargins(dp(20), dp(20), dp(20), dp(20));
        preview.addView(outline, frameParams);
        panel.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));

        if (activity.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FLASH)) {
            Button flash = new Button(activity);
            flash.setText("Фонарик");
            flash.setTextColor(text);
            flash.setBackgroundColor(Color.TRANSPARENT);
            flash.setOnClickListener(v -> {
                torch = !torch;
                camera.setTorch(torch);
                flash.setText(torch ? "Выключить фонарик" : "Фонарик");
                flash.setSelected(torch);
            });
            panel.addView(flash, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        setContentView(panel);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.55f);
            window.setGravity(Gravity.CENTER);
        }
        camera.addStateListener(new CameraPreview.StateListener() {
            public void previewSized() {}
            public void previewStarted() {}
            public void previewStopped() {}
            public void cameraClosed() {}
            public void cameraError(Exception exception) {
                if (!isShowing() || delivered) return;
                delivered = true;
                dismiss();
                error.accept("Не удалось открыть камеру. Закройте другие приложения, использующие её, и попробуйте снова.");
            }
        });
        camera.decodeSingle(barcode -> {
            if (!isShowing() || delivered || barcode.getText() == null) return;
            delivered = true;
            String value = barcode.getText();
            dismiss();
            result.accept(value);
        });
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    void fitWindow() {
        Window window = getWindow();
        if (window == null) return;
        var metrics = activity.getResources().getDisplayMetrics();
        int width = Math.min(dp(520), metrics.widthPixels - dp(32));
        int height = Math.min(dp(440), metrics.heightPixels - dp(72));
        window.setLayout(Math.max(dp(200), width), Math.max(dp(180), height));
    }

    @Override protected void onStart() {
        super.onStart();
        fitWindow();
        camera.resume();
    }

    @Override public void dismiss() {
        camera.stopDecoding();
        camera.pause();
        super.dismiss();
    }
}
