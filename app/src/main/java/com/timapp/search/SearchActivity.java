package com.timapp.search;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SearchActivity extends Activity {
    private static final int HEADER = 0, APP = 1, ACTION = 2;

    private float dp;
    private LinearLayout root;
    private EditText input;
    private ListView list;
    private RailView rail;
    private List<AppItem> apps = Collections.emptyList();
    /** Moi dong la: Character (tieu de nhom), AppItem, hoac String (tieu de / hanh dong). */
    private final List<Object> rows = new ArrayList<>();
    private final List<Integer> jumps = new ArrayList<>();
    private AppItem best;
    private String query = "";
    private boolean closing, hasUpdate;
    private final Rows adapter = new Rows();
    private final AppRepo.Listener onApps = a -> { apps = a; refresh(false); };

    private int px(float v) { return Math.round(v * dp); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setDecorFitsSystemWindows(false);
        build();
        blur();
        AppRepo.get(this).setListener(onApps);
        input.requestFocus();
        root.setTranslationX(getResources().getDisplayMetrics().widthPixels);
        root.animate().translationX(0).setDuration(220).setInterpolator(new DecelerateInterpolator(2f));
    }

    /** Lam mo do GPU cua he thong xu ly, chi khi man hinh nay dang mo. Tiet kiem pin thi he thong tu tat. */
    private void blur() {
        boolean ok = Build.VERSION.SDK_INT >= 31
                && getSystemService(WindowManager.class).isCrossWindowBlurEnabled();
        if (ok) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.setBlurBehindRadius(px(28));
            getWindow().setAttributes(lp);
        }
        root.setBackgroundColor(ok ? 0x8C80868A : 0xF06C7276);
    }

    private void build() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });

        LinearLayout top = new LinearLayout(this);
        top.setPadding(px(16), px(10), px(16), px(8));
        input = new EditText(this);
        input.setBackground(round(26, 0x2BFFFFFF));
        input.setPadding(px(18), 0, px(18), 0);
        input.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        input.setCompoundDrawablePadding(px(12));
        input.setHint("Tìm ứng dụng");
        input.setHintTextColor(0xFFF4F4F4);
        input.setTextColor(Color.WHITE);
        input.setTextSize(18);
        input.setShadowLayer(px(2), 0, 0, 0x59000000);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setOnEditorActionListener((v, id, e) -> {
            if (e != null && e.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            if (best != null) launch(best);
            return true;
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) { query = s.toString().trim(); refresh(true); }
        });
        top.addView(input, new LinearLayout.LayoutParams(0, px(52), 1));

        ImageButton x = new ImageButton(this);
        x.setImageResource(R.drawable.ic_close);
        x.setBackground(round(26, 0x2BFFFFFF));
        x.setContentDescription("Đóng");
        x.setOnClickListener(v -> close());
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(px(52), px(52));
        xp.setMarginStart(px(12));
        top.addView(x, xp);
        root.addView(top);

        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(0x22FFFFFF));
        list.setVerticalScrollBarEnabled(false);
        list.setPadding(px(16), 0, px(44), px(12));
        list.setClipToPadding(false);
        list.setOnItemClickListener((p, v, i, id) -> {
            Object r = rows.get(i);
            if (r instanceof AppItem) launch((AppItem) r);
            else if (hasUpdate && i == 0) {
                startActivity(new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            } else if (adapter.getItemViewType(i) == ACTION) elsewhere(i == rows.size() - 1);
        });
        list.setOnItemLongClickListener((p, v, i, id) -> {
            Object r = rows.get(i);
            if (!(r instanceof AppItem)) return false;
            AppItem a = (AppItem) r;
            try {
                getSystemService(LauncherApps.class).startAppDetailsActivity(
                        a.info.getComponentName(), a.info.getUser(), null, null);
            } catch (RuntimeException e) {
                failed();
            }
            return true;
        });
        body.addView(list, new FrameLayout.LayoutParams(-1, -1));
        rail = new RailView(this, i -> list.setSelection(jumps.get(i)));
        body.addView(rail, new FrameLayout.LayoutParams(px(40), -1, Gravity.END));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private GradientDrawable round(float r, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(r * dp);
        d.setColor(color);
        return d;
    }

    private void refresh(boolean toTop) {
        rows.clear();
        jumps.clear();
        best = null;
        String q = VnText.fold(query);
        StringBuilder letters = new StringBuilder();
        if (query.isEmpty()) {
            String newer = Ota.known(this);
            hasUpdate = newer != null;
            if (hasUpdate) rows.add("Có bản mới " + newer + ". Chạm để cập nhật");
            char last = 0;
            for (AppItem a : apps) {
                if (a.section != last) {
                    last = a.section;
                    letters.append(last);
                    jumps.add(rows.size());
                    rows.add(last);
                }
                rows.add(a);
            }
        } else {
            hasUpdate = false;
            List<List<AppItem>> found = new ArrayList<>();
            for (int i = 0; i < 4; i++) found.add(new ArrayList<>());
            for (AppItem a : apps) {
                int s = q.isEmpty() ? -1 : VnText.score(a.folded, a.initials, q);
                if (s >= 0) found.get(s).add(a);
            }
            for (List<AppItem> f : found) rows.addAll(f);
            if (!rows.isEmpty()) best = (AppItem) rows.get(0);
            else rows.add("Không có ứng dụng phù hợp");
            rows.add("Tìm “" + query + "” trên kho ứng dụng");
            rows.add("Tìm “" + query + "” trên web");
        }
        rail.setLetters(letters.toString());
        rail.setVisibility(query.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
        if (toTop) list.setSelection(0);
    }

    private void launch(AppItem a) {
        try {
            getSystemService(LauncherApps.class)
                    .startMainActivity(a.info.getComponentName(), a.info.getUser(), null, null);
            finish();
        } catch (RuntimeException e) {
            failed();
        }
    }

    private void elsewhere(boolean web) {
        Intent i = web
                ? new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
                : new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?c=apps&q=" + Uri.encode(query)));
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        } catch (ActivityNotFoundException e) {
            if (!web) { failed(); return; }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            } catch (ActivityNotFoundException e2) {
                failed();
            }
        }
    }

    private void failed() { Toast.makeText(this, "Không mở được", Toast.LENGTH_SHORT).show(); }

    private void close() {
        if (closing) return;
        closing = true;
        getWindow().getInsetsController().hide(WindowInsets.Type.ime());
        root.animate().translationX(root.getWidth()).setDuration(180).withEndAction(this::finish);
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { close(); }

    @Override protected void onStop() {
        super.onStop();
        OverlayService.searchClosed();
        Ota.maybeCheck(this);
        if (!isFinishing()) finish();
    }

    @Override protected void onDestroy() {
        AppRepo.get(this).clearListener(onApps);
        super.onDestroy();
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 3; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return getItemViewType(i) != HEADER; }

        @Override public int getItemViewType(int i) {
            Object r = rows.get(i);
            if (r instanceof AppItem) return APP;
            if (hasUpdate && i == 0) return ACTION;
            return !query.isEmpty() && i >= rows.size() - 2 ? ACTION : HEADER;
        }

        @Override public View getView(int i, View v, ViewGroup parent) {
            Object r = rows.get(i);
            int type = getItemViewType(i);
            if (type != APP) {
                TextView t = (TextView) v;
                if (t == null) {
                    t = text(type == HEADER ? 15 : 16, Color.WHITE);
                    t.setPadding(px(8), type == HEADER ? px(10) : 0, px(8), px(4));
                    if (type == HEADER) t.setTypeface(Typeface.DEFAULT_BOLD);
                    else { t.setMinHeight(px(56)); t.setGravity(Gravity.CENTER_VERTICAL); }
                }
                t.setText(r.toString());
                return t;
            }
            Holder h;
            if (v == null) {
                LinearLayout row = new LinearLayout(SearchActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(px(62));
                row.setPadding(px(8), 0, px(8), 0);
                h = new Holder();
                h.icon = new ImageView(SearchActivity.this);
                row.addView(h.icon, new LinearLayout.LayoutParams(px(46), px(46)));
                h.name = text(17, Color.WHITE);
                h.name.setMaxLines(1);
                h.name.setEllipsize(TextUtils.TruncateAt.END);
                h.name.setPadding(px(16), 0, px(8), 0);
                row.addView(h.name, new LinearLayout.LayoutParams(0, -2, 1));
                h.enter = text(13, Color.WHITE);
                h.enter.setText("Enter để mở");
                row.addView(h.enter);
                h.mark = round(16, 0x33FFFFFF);
                row.setTag(h);
                v = row;
            } else {
                h = (Holder) v.getTag();
            }
            AppItem a = (AppItem) r;
            h.name.setText(a.label);
            h.enter.setVisibility(a == best ? View.VISIBLE : View.GONE);
            v.setBackground(a == best ? h.mark : null);
            AppRepo.get(SearchActivity.this).icon(a, h.icon);
            return v;
        }

        private TextView text(float sp, int color) {
            TextView t = new TextView(SearchActivity.this);
            t.setTextSize(sp);
            t.setTextColor(color);
            t.setShadowLayer(px(2), 0, 0, 0x59000000);
            return t;
        }
    }

    private static final class Holder {
        ImageView icon;
        TextView name, enter;
        GradientDrawable mark;
    }
}
