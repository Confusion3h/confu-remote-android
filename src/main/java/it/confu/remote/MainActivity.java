package it.confu.remote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(16, 17, 22);
    private static final int CARD = Color.rgb(23, 24, 31);
    private static final int INSET = Color.rgb(15, 16, 21);
    private static final int LINE = Color.rgb(59, 62, 73);
    private static final int TEXT = Color.rgb(247, 247, 250);
    private static final int MUTED = Color.rgb(185, 190, 207);
    private static final int BLUE = Color.rgb(203, 216, 248);
    private static final int MINT = Color.rgb(166, 230, 199);
    private static final int PEACH = Color.rgb(255, 207, 183);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private ConnectivityManager connectivity;
    private EditText macField;
    private EditText broadcastField;
    private EditText consoleField;
    private TextView wakeStatus;
    private TextView consoleStatus;
    private TextView wifiStatus;
    private Button wakeButton;
    private boolean sending;
    private long lastWakeTap;
    private float density;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("confu-local", MODE_PRIVATE);
        connectivity = getSystemService(ConnectivityManager.class);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(scroll);

        FrameLayout container = new FrameLayout(this);
        scroll.addView(container, new ScrollView.LayoutParams(-1, -2));
        LinearLayout shell = column();
        shell.setPadding(dp(16), dp(14), dp(16), dp(24));
        final int width = getResources().getConfiguration().screenWidthDp;
        FrameLayout.LayoutParams shellSize = new FrameLayout.LayoutParams(width >= 560 ? dp(550) : -1,
            -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        container.addView(shell, shellSize);

        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(10), 0, dp(12), 0);
        header.setBackground(box(CARD, LINE, 32));
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.confu_icon);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mark, new LinearLayout.LayoutParams(dp(35), dp(35)));
        TextView wordmark = label("Confu Remote", 16, TEXT);
        wordmark.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams wordSize = new LinearLayout.LayoutParams(0, -2, 1f);
        wordSize.leftMargin = dp(7);
        header.addView(wordmark, wordSize);
        wifiStatus = mono("Wi-Fi", 11, MUTED);
        header.addView(wifiStatus, new LinearLayout.LayoutParams(-2, -2));
        shell.addView(header, new LinearLayout.LayoutParams(-1, dp(51)));

        LinearLayout hero = column();
        hero.setPadding(dp(18), dp(18), dp(18), dp(19));
        hero.setBackground(new HeroBackground());
        add(shell, hero, 12);
        LinearLayout heroTop = row();
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView overline = mono("01   RETE LOCALE", 11, BLUE);
        heroTop.addView(overline, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView orb = new ImageView(this);
        orb.setImageResource(R.drawable.confu_icon);
        orb.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heroTop.addView(orb, new LinearLayout.LayoutParams(dp(41), dp(41)));
        add(hero, heroTop, 0);
        TextView title = label("Accendi il PC.", 43, TEXT);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        title.setLetterSpacing(-.06f);
        title.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        add(hero, title, 0);
        TextView lead = label("Dal telefono, sulla stessa rete Wi-Fi. Nessun dispositivo intermedio.", 15, MUTED);
        add(hero, lead, 7);

        LinearLayout pc = card(shell, "02   WAKE-ON-LAN", "Il tuo PC");
        macField = field(pc, "MAC Ethernet del PC", "00:11:22:33:44:55", prefs.getString("mac", ""), 24);
        broadcastField = field(pc, "Broadcast IPv4 · facoltativo", WakePacket.DEFAULT_BROADCAST,
            prefs.getString("broadcast", WakePacket.DEFAULT_BROADCAST), 15);
        wakeButton = button("Accendi il PC", true);
        wakeButton.setOnClickListener(v -> wake());
        add(pc, wakeButton, 13);
        Button savePC = button("Salva configurazione", false);
        savePC.setOnClickListener(v -> savePcOnly());
        add(pc, savePC, 6);
        wakeStatus = feedback();
        add(pc, wakeStatus, 8);
        add(pc, label("Il PC deve restare alimentato e avere Wake-on-LAN attivo. L’app invia il segnale, ma non può verificare da sola che il PC si sia avviato.", 13, MUTED), 7);

        LinearLayout ai = card(shell, "03   DOPO L’AVVIO", "Console AI");
        add(ai, label("Quando il PC è online, apri il suo pannello privato per inviare un lavoro a Codex o Cursor.", 14, MUTED), 5);
        consoleField = field(ai, "Indirizzo HTTPS del PC · facoltativo", "https://mio-pc…", prefs.getString("console", ""), 512);
        consoleField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        Button open = button("Apri Console AI", true);
        open.setOnClickListener(v -> openConsole());
        add(ai, open, 13);
        Button saveConsole = button("Salva indirizzo", false);
        saveConsole.setOnClickListener(v -> saveConsoleOnly());
        add(ai, saveConsole, 6);
        consoleStatus = feedback();
        add(ai, consoleStatus, 8);
        TextView footer = mono("CONFU OS / ANDROID PREVIEW 0.1", 10, MUTED);
        footer.setGravity(Gravity.CENTER);
        add(shell, footer, 16);
        // Keep the keyboard idle until a field is selected.
        shell.setFocusableInTouchMode(true);
        shell.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        if (wifiStatus == null) return;
        boolean present = chooseWifi(null) != null;
        wifiStatus.setText(present ? "Wi-Fi connesso" : "Wi-Fi assente");
        wifiStatus.setTextColor(present ? MINT : PEACH);
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void savePcOnly() {
        try {
            savePC();
            hideKeyboard();
            message(wakeStatus, "Configurazione PC salvata su questo telefono.", false);
        } catch (IllegalArgumentException ex) {
            message(wakeStatus, ex.getMessage(), true);
        }
    }

    private String[] savePC() {
        final String mac = WakePacket.normalizedMac(trim(macField));
        final String broadcast = WakePacket.normalizedBroadcast(trim(broadcastField));
        prefs.edit().putString("mac", mac).putString("broadcast", broadcast).apply();
        macField.setText(mac);
        broadcastField.setText(broadcast);
        return new String[] { mac, broadcast };
    }

    private void wake() {
        final long now = android.os.SystemClock.elapsedRealtime();
        if (sending || (lastWakeTap > 0 && now - lastWakeTap < 2000)) return;
        final byte[] payload;
        final Inet4Address broadcast;
        try {
            final String[] target = savePC();
            payload = WakePacket.create(target[0]);
            broadcast = WakePacket.ipv4(target[1]);
        } catch (IllegalArgumentException ex) {
            message(wakeStatus, ex.getMessage(), true);
            return;
        }
        final Network wifi = chooseWifi(broadcast);
        if (wifi == null) {
            if (chooseWifi(null) == null) {
                wifiStatus.setText("Wi-Fi assente");
                wifiStatus.setTextColor(PEACH);
                message(wakeStatus, "Collegati al Wi-Fi della stessa rete del PC. Non uso i dati mobili.", true);
            } else {
                message(wakeStatus, "Questo indirizzo non è un broadcast della rete Wi-Fi attuale. Usa quello della tua sottorete o 255.255.255.255.", true);
            }
            return;
        }
        lastWakeTap = now;
        wifiStatus.setText("Wi-Fi connesso");
        wifiStatus.setTextColor(MINT);
        hideKeyboard();
        sending = true;
        wakeButton.setEnabled(false);
        message(wakeStatus, "Invio del pacchetto sulla rete Wi-Fi…", false);
        executor.execute(() -> {
            boolean ok = false;
            try (DatagramSocket socket = new DatagramSocket((java.net.SocketAddress) null)) {
                wifi.bindSocket(socket);
                socket.setBroadcast(true);
                socket.bind(new InetSocketAddress(0));
                socket.send(new DatagramPacket(payload, payload.length, broadcast, WakePacket.PORT));
                ok = true;
            } catch (IOException | SecurityException ignored) {
                // Never fall back to another network or an externally routed destination.
            }
            final boolean sent = ok;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                sending = false;
                wakeButton.setEnabled(true);
                if (sent) message(wakeStatus, "Pacchetto Wake-on-LAN inviato. Attendi l’avvio del PC.", false);
                else message(wakeStatus, "Invio non riuscito. Controlla la rete Wi-Fi e riprova.", true);
            });
        });
    }

    @SuppressWarnings("deprecation") // Used to enumerate Wi-Fi even when VPN or mobile data is default.
    private Network chooseWifi(Inet4Address broadcast) {
        if (connectivity == null) return null;
        final Network active = connectivity.getActiveNetwork();
        if (wifiAllows(active, broadcast)) return active;
        for (Network candidate : connectivity.getAllNetworks()) {
            if (wifiAllows(candidate, broadcast)) return candidate;
        }
        return null;
    }

    private boolean wifiAllows(Network network, Inet4Address target) {
        if (network == null) return false;
        final NetworkCapabilities capabilities = connectivity.getNetworkCapabilities(network);
        if (capabilities == null || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return false;
        if (target == null) return true;
        final LinkProperties properties = connectivity.getLinkProperties(network);
        if (properties == null) return false;
        for (LinkAddress local : properties.getLinkAddresses()) {
            if (local.getAddress() instanceof Inet4Address
                && WakePacket.permittedBroadcast(target, local.getAddress(), local.getPrefixLength())) return true;
        }
        return false;
    }

    private void saveConsoleOnly() {
        try {
            String address = saveConsole();
            hideKeyboard();
            message(consoleStatus, address.isEmpty() ? "Indirizzo rimosso." : "Indirizzo salvato.", false);
        } catch (IllegalArgumentException ex) {
            message(consoleStatus, ex.getMessage(), true);
        }
    }

    private String saveConsole() {
        final String address = trim(consoleField);
        if (!address.isEmpty()) validateConsole(address);
        prefs.edit().putString("console", address).apply();
        return address;
    }

    private static void validateConsole(String address) {
        try {
            final URI verified = new URI(address);
            if ("https".equalsIgnoreCase(verified.getScheme()) && verified.getHost() != null
                && verified.getRawUserInfo() == null && verified.getRawQuery() == null
                && verified.getRawFragment() == null && verified.getPort() <= 65535) return;
        } catch (URISyntaxException ignored) { }
        throw new IllegalArgumentException("Usa un indirizzo HTTPS valido, senza token, query o frammenti.");
    }

    private void openConsole() {
        try {
            final String address = saveConsole();
            if (address.isEmpty()) {
                message(consoleStatus, "Inserisci l’indirizzo HTTPS della Console AI del PC.", true);
                return;
            }
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address).normalizeScheme())
                .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (IllegalArgumentException ex) {
            message(consoleStatus, ex.getMessage(), true);
        } catch (ActivityNotFoundException ex) {
            message(consoleStatus, "Nessun browser disponibile su questo telefono.", true);
        }
    }

    private static String trim(EditText input) { return input.getText().toString().trim(); }
    private void hideKeyboard() {
        final View focus = getCurrentFocus();
        final InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (focus != null && keyboard != null) keyboard.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }
    private void message(TextView view, String text, boolean isError) {
        view.setTextColor(isError ? PEACH : MINT);
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }
    private LinearLayout card(LinearLayout shell, String overline, String heading) {
        LinearLayout card = column();
        card.setBackground(box(CARD, LINE, 20));
        card.setPadding(dp(16), dp(15), dp(16), dp(17));
        add(shell, card, 11);
        add(card, mono(overline, 10, BLUE), 0);
        TextView title = label(heading, 26, TEXT);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setLetterSpacing(-.035f);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        add(card, title, 4);
        return card;
    }
    private EditText field(LinearLayout parent, String caption, String hint, String value, int limit) {
        EditText field = new EditText(this);
        final int id = View.generateViewId();
        field.setId(id);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setTextSize(15);
        field.setTextColor(TEXT);
        field.setHintTextColor(MUTED);
        field.setHint(hint);
        field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(limit) });
        field.setText(value);
        field.setPadding(dp(12), dp(8), dp(12), dp(8));
        field.setMinHeight(dp(48));
        field.setBackground(box(INSET, LINE, 13));
        TextView label = label(caption, 12, TEXT);
        label.setLabelFor(id);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        add(parent, label, 11);
        add(parent, field, 4);
        return field;
    }
    private TextView label(String content, float size, int color) {
        TextView view = new TextView(this);
        view.setText(content);
        view.setTextColor(color);
        view.setTextSize(size);
        return view;
    }
    private TextView mono(String content, float size, int color) {
        TextView view = label(content, size, color);
        view.setTypeface(Typeface.MONOSPACE);
        view.setLetterSpacing(.035f);
        return view;
    }
    private TextView feedback() {
        TextView status = label("", 13, MINT);
        status.setVisibility(View.GONE);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return status;
    }
    private Button button(String text, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? BG : TEXT);
        button.setMinHeight(dp(49));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        Drawable fill = box(primary ? Color.rgb(226, 231, 244) : Color.rgb(32, 34, 43), LINE, 35);
        button.setBackground(new RippleDrawable(
            ColorStateList.valueOf(primary ? 0x21000000 : 0x28FFFFFF), fill, null));
        return button;
    }
    private GradientDrawable box(int color, int stroke, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        background.setStroke(dp(1), stroke);
        return background;
    }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }
    private void add(LinearLayout destination, View view, int margin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(margin);
        destination.addView(view, size);
    }
    private int dp(float pixels) { return Math.round(density * pixels); }

    private final class HeroBackground extends Drawable {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas canvas) {
            RectF bounds = new RectF(getBounds());
            float corner = dp(23);
            if (bounds.isEmpty()) return;
            brush.setColor(0xFF1A1B24);
            canvas.drawRoundRect(bounds, corner, corner, brush);
            float width = bounds.width();
            float height = bounds.height();
            brush.setShader(new RadialGradient(bounds.right, bounds.top, Math.max(width, height),
                0x735D3E5D, 0x005D3E5D, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(bounds, corner, corner, brush);
            brush.setShader(new RadialGradient(bounds.left + width * .7f, bounds.bottom + height * .32f,
                Math.max(width, height) * .85f, 0x80405C93, 0x00405C93, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(bounds, corner, corner, brush);
            brush.setShader(null);
            android.graphics.Path clip = new android.graphics.Path();
            clip.addRoundRect(bounds, corner, corner, android.graphics.Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            brush.setColor(0x15EDF3FF);
            brush.setStrokeWidth(1);
            final int step = dp(27);
            for (float x = bounds.left + step; x < bounds.right; x += step) canvas.drawLine(x, bounds.top, x, bounds.bottom, brush);
            for (float y = bounds.top + step; y < bounds.bottom; y += step) canvas.drawLine(bounds.left, y, bounds.right, y, brush);
            canvas.restore();
            brush.setStyle(Paint.Style.STROKE);
            brush.setColor(0xFF4A4D5C);
            canvas.drawRoundRect(bounds, corner, corner, brush);
            brush.setStyle(Paint.Style.FILL);
        }
        @Override public void setAlpha(int alpha) { brush.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { brush.setColorFilter(colorFilter); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
