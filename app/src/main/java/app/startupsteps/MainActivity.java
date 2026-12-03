package app.startupsteps;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import app.startupsteps.Curriculum.Lesson;
import app.startupsteps.Curriculum.Stage;

public final class MainActivity extends Activity {
    private static final int MATCH = -1, WRAP = -2;
    private static final int WHITE = 0xFFFFFFFF, VIOLET = 0xFF362687;
    private static final int LAVENDER = 0xFFE9E2FF, GOLD = 0xFFF8D780;
    private static final String[] TABS = {"Learn", "Roadmap", "Glossary", "Saved"};
    private Curriculum curriculum;
    private SharedPreferences preferences;
    private final ArrayDeque<String> history = new ArrayDeque<>();
    private String screen = "Learn", query = "";
    private LinearLayout root;
    private ScrollView scroll;
    private boolean dark;
    private int paper, panel, ink, muted, border, accent, tint;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("learning", MODE_PRIVATE);
        try (java.io.InputStream lessons = getAssets().open("curriculum.txt");
             java.io.InputStream examples = getAssets().open("detail.txt")) {
            curriculum = Curriculum.read(lessons, examples);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the bundled curriculum", e);
        }
        if (state != null) {
            screen = state.getString("screen", "Learn");
            query = state.getString("query", "");
            ArrayList<String> previous = state.getStringArrayList("history");
            if (previous != null) history.addAll(previous);
        }
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        savePosition();
        state.putString("screen", screen);
        state.putString("query", query);
        state.putStringArrayList("history", new ArrayList<>(history));
        super.onSaveInstanceState(state);
    }

    @Override protected void onPause() {
        savePosition();
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (!history.isEmpty()) {
            savePosition();
            screen = history.pop();
            render();
        } else if (!screen.equals("Learn")) {
            tab("Learn");
        } else {
            super.onBackPressed();
        }
    }

    private void go(String target) {
        savePosition();
        hideKeyboard();
        history.push(screen);
        screen = target;
        render();
    }

    private void tab(String target) {
        if (screen.equals(target)) return;
        savePosition();
        hideKeyboard();
        history.clear();
        screen = target;
        render();
    }

    private void open(Lesson lesson) {
        preferences.edit().putString("recent", lesson.id).apply();
        go("lesson:" + lesson.id);
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(focused.getWindowToken(), 0);
    }

    private void savePosition() {
        if (scroll == null || !screen.startsWith("lesson:")) return;
        int position = Math.round(scroll.getScrollY() / getResources().getDisplayMetrics().density);
        preferences.edit().putInt("position:" + screen.substring(7), position).apply();
    }

    @SuppressWarnings("deprecation")
    private void render() {
        String mode = preferences.getString("theme", "Device");
        boolean systemDark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        dark = mode.equals("Dark") || (mode.equals("Device") && systemDark);
        paper = dark ? 0xFF171521 : 0xFFF8F6F1;
        panel = dark ? 0xFF231F2E : WHITE;
        ink = dark ? 0xFFF7F1FC : 0xFF241D35;
        muted = dark ? 0xFFC4B9D0 : 0xFF625A6C;
        border = dark ? 0xFF51465F : 0xFFE2DBEA;
        accent = dark ? 0xFFD0BFFF : 0xFF4D35B4;
        tint = dark ? 0xFF30254B : 0xFFEFEAFF;
        scroll = null;
        root = column();
        root.setBackgroundColor(paper);
        root.setFocusableInTouchMode(true);
        getWindow().setStatusBarColor(0);
        getWindow().setNavigationBarColor(0);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right,
                        Math.max(safe.bottom, insets.getInsets(WindowInsets.Type.ime()).bottom));
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(root);
        root.requestFocus();
        root.requestApplyInsets();
        if (screen.startsWith("lesson:")) {
            lesson(curriculum.byId.get(screen.substring(7)));
            return;
        }
        if (screen.startsWith("stage:")) {
            stage(curriculum.stages.get(Integer.parseInt(screen.substring(6)) - 1));
            return;
        }
        switch (screen) {
            case "Roadmap": roadmap(); break;
            case "Glossary": glossary(); break;
            case "Saved": saved(); break;
            case "Settings": settings(); return;
            default: learn();
        }
        navigation();
    }

    private void header(String title, boolean back) {
        LinearLayout bar = row();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(4), dp(12), dp(4));
        root.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (back) bar.addView(iconButton("back", "Go back", this::onBackPressed));
        TextView label = text(title, 19, ink, true);
        if (Build.VERSION.SDK_INT >= 28) label.setAccessibilityHeading(true);
        label.setPadding(dp(8), dp(4), dp(8), dp(4));
        bar.addView(label, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (!back) bar.addView(iconButton("settings", "Reading settings", () -> go("Settings")));
    }

    private LinearLayout page() {
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        FrameLayout frame = new FrameLayout(this);
        scroll.addView(frame, new ScrollView.LayoutParams(MATCH, WRAP));
        LinearLayout content = column();
        content.setPadding(dp(20), dp(12), dp(20), dp(32));
        frame.addView(content, new FrameLayout.LayoutParams(innerWidth(), WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        return content;
    }

    private int innerWidth() {
        int width = getResources().getConfiguration().screenWidthDp;
        return width > 700 ? dp(680) : MATCH;
    }

    private void learn() {
        header("Startup Steps", false);
        LinearLayout content = page();
        Lesson recent = curriculum.byId.get(preferences.getString("recent", ""));
        Lesson next = null;
        for (Lesson item : curriculum.lessons) {
            if (!isRead(item)) {
                next = item;
                break;
            }
        }
        Lesson featured = recent != null && !isRead(recent) ? recent : next;
        final Lesson target = featured == null ? curriculum.lessons.get(0) : featured;
        LinearLayout hero = column();
        hero.setPadding(dp(20), dp(16), dp(20), dp(20));
        hero.setBackground(shape(VIOLET, 24, 0));
        content.addView(hero);
        LinearLayout banner = row();
        banner.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(banner);
        banner.addView(heading("Learn how startups work", 33, WHITE),
                new LinearLayout.LayoutParams(0, WRAP, 1));
        if (getResources().getConfiguration().fontScale < 1.4f) {
            banner.addView(new Icon("steps", GOLD), new LinearLayout.LayoutParams(dp(72), dp(64)));
        }
        copy(hero, "Start with the basics and connect each new term to what you already know.", 16, LAVENDER);
        space(hero, 16);
        String action = recent == null ? "Start learning" : next == null ? "Revisit the basics" : "Open " + target.title;
        button(hero, action, VIOLET, GOLD, () -> open(target));
        space(content, 24);
        content.addView(heading("Your progress", 25, ink));
        int done = completed(curriculum.lessons);
        copy(content, done + " of " + curriculum.lessons.size() + " lessons read", 15, muted);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(curriculum.lessons.size());
        progress.setProgress(done);
        progress.setProgressTintList(ColorStateList.valueOf(accent));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(border));
        progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(progress, new LinearLayout.LayoutParams(MATCH, dp(20)));
        space(content, 20);
        content.addView(heading(next == null ? "Explore again" : "Recommended next", 23, ink));
        space(content, 8);
        lessonCard(content, next == null ? target : next);
        space(content, 12);
        button(content, "See the full roadmap", accent, tint, () -> tab("Roadmap"));
    }

    private void roadmap() {
        header("Roadmap", false);
        LinearLayout content = page();
        content.addView(heading("Your learning path", 31, ink));
        copy(content, "Work through the stages in order, or jump to the idea you need today.", 16, muted);
        space(content, 20);
        for (Stage stage : curriculum.stages) {
            int count = completed(stage.lessons);
            String status = count == stage.lessons.size() ? "Complete" : count + " / " + stage.lessons.size() + " read";
            String number = String.format(Locale.ROOT, "%02d", stage.number);
            card(content, number, stage.title, stage.summary + "\n" + status, () -> go("stage:" + stage.number));
            space(content, 10);
        }
    }

    private void stage(Stage stage) {
        header("Roadmap", true);
        LinearLayout content = page();
        copy(content, "STAGE " + stage.number + " OF " + curriculum.stages.size(), 13, accent);
        content.addView(heading(stage.title, 32, ink));
        copy(content, stage.summary, 16, muted);
        space(content, 20);
        for (Lesson lesson : stage.lessons) {
            lessonCard(content, lesson);
            space(content, 8);
        }
        if (stage.number < curriculum.stages.size()) {
            Stage next = curriculum.stages.get(stage.number);
            button(content, "Next stage: " + next.title, accent, tint, () -> go("stage:" + next.number));
        }
    }

    private void glossary() {
        header("Glossary", false);
        LinearLayout search = column();
        search.setPadding(dp(20), dp(8), dp(20), dp(8));
        LinearLayout.LayoutParams searchSize = new LinearLayout.LayoutParams(innerWidth(), WRAP);
        searchSize.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(search, searchSize);
        EditText field = new EditText(this);
        field.setId(View.generateViewId());
        field.setSingleLine(true);
        field.setTextSize(16);
        field.setTextColor(ink);
        field.setHintTextColor(muted);
        field.setHint("Try MVP or cash flow");
        field.setMinHeight(dp(52));
        field.setPadding(dp(14), dp(8), dp(14), dp(8));
        field.setBackground(focusBackground(panel, 14, border));
        TextView label = text("Search terms", 15, ink, true);
        label.setLabelFor(field.getId());
        search.addView(label);
        space(search, 6);
        search.addView(field, new LinearLayout.LayoutParams(MATCH, WRAP));
        field.setText(query);
        field.setSelection(query.length());

        TextView empty = text("No matching terms. Try a shorter word or an abbreviation.", 16, muted, false);
        empty.setPadding(dp(20), dp(12), dp(20), dp(12));
        empty.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(empty);
        ListView list = new ListView(this);
        list.setPadding(dp(20), 0, dp(20), dp(12));
        list.setClipToPadding(false);
        list.setDivider(null);
        LinearLayout.LayoutParams listSize = new LinearLayout.LayoutParams(innerWidth(), 0, 1);
        listSize.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(list, listSize);
        list.setEmptyView(empty);
        LessonAdapter adapter = new LessonAdapter(curriculum.search(query));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, item, position, id) -> open(adapter.getItem(position)));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                query = value.toString();
                adapter.items = curriculum.search(query);
                adapter.notifyDataSetChanged();
                list.setSelection(0);
            }
            @Override public void afterTextChanged(Editable value) {}
        });
    }

    private final class LessonAdapter extends BaseAdapter {
        private List<Lesson> items;
        LessonAdapter(List<Lesson> items) { this.items = items; }
        @Override public int getCount() { return items.size(); }
        @Override public Lesson getItem(int index) { return items.get(index); }
        @Override public long getItemId(int index) { return getItem(index).index; }
        @Override public boolean hasStableIds() { return true; }
        @Override public View getView(int index, View recycled, android.view.ViewGroup parent) {
            LinearLayout entry = (LinearLayout) recycled;
            if (entry == null) {
                entry = column();
                entry.setPadding(dp(6), dp(10), dp(6), dp(8));
                entry.setMinimumHeight(dp(60));
                entry.addView(text("", 17, ink, true));
                entry.addView(text("", 14, muted, false));
                space(entry, 6);
                divider(entry);
            }
            Lesson item = getItem(index);
            ((TextView) entry.getChildAt(0)).setText(item.title);
            ((TextView) entry.getChildAt(1)).setText(item.stage.title + (isRead(item) ? " · Read" : ""));
            return entry;
        }
    }

    private void saved() {
        header("Saved", false);
        LinearLayout content = page();
        content.addView(heading("Your bookmarks", 31, ink));
        space(content, 10);
        boolean any = false;
        for (Lesson item : curriculum.lessons) {
            if (isSaved(item)) {
                any = true;
                lessonCard(content, item);
                space(content, 8);
            }
        }
        if (!any) {
            copy(content, "Bookmark a lesson while reading and it will appear here.", 16, muted);
            space(content, 16);
            button(content, "Browse the glossary", accent, tint, () -> tab("Glossary"));
        }
    }

    private void lesson(Lesson item) {
        header("Lesson", true);
        LinearLayout content = page();
        copy(content, "STAGE " + item.stage.number + " · " + item.stage.title.toUpperCase(Locale.ROOT), 13, accent);
        content.addView(heading(item.title, 35, ink));
        space(content, 12);
        boolean saved = isSaved(item);
        Button save = button(content, saved ? "Remove bookmark" : "Bookmark lesson", accent, tint, null);
        save.setSelected(saved);
        save.setOnClickListener(view -> {
            boolean selected = !isSaved(item);
            preferences.edit().putBoolean("saved:" + item.id, selected).apply();
            save.setSelected(selected);
            save.setText(selected ? "Remove bookmark" : "Bookmark lesson");
            save.announceForAccessibility(selected ? "Bookmarked" : "Bookmark removed");
        });
        space(content, 18);
        LinearLayout definition = column();
        definition.setPadding(dp(16), dp(14), dp(16), dp(16));
        definition.setBackground(shape(tint, 16, 0));
        content.addView(definition);
        section(definition, "In simple words", item.definition);
        space(content, 20);
        if (!item.prerequisites.isEmpty()) {
            content.addView(heading("Learn these first", 20, ink));
            space(content, 6);
            for (String id : item.prerequisites) {
                lessonCard(content, curriculum.byId.get(id));
                space(content, 8);
            }
            space(content, 10);
        }
        section(content, "An everyday example", item.story);
        section(content, "How it works", item.explanation);
        section(content, "A closer look", curriculum.examples.get(item.id));
        section(content, "Why it matters", item.impact);
        section(content, "Easy to mix up", item.distinction);
        Uri reference = Uri.parse(item.reference());
        button(content, "Reference · " + reference.getHost().replaceFirst("^www\\.", ""), accent, tint,
                () -> openReference(item.reference()));
        space(content, 16);
        Button mark = button(content, isRead(item) ? "Mark as unread" : "Mark as read", WHITE, VIOLET, null);
        mark.setSelected(isRead(item));
        mark.setOnClickListener(view -> {
            boolean read = !isRead(item);
            preferences.edit().putBoolean("read:" + item.id, read).apply();
            mark.setSelected(read);
            mark.setText(read ? "Mark as unread" : "Mark as read");
            mark.announceForAccessibility(read ? "Marked as read" : "Marked as unread");
        });
        if (item.index + 1 < curriculum.lessons.size()) {
            space(content, 18);
            content.addView(heading("Learn next", 20, ink));
            space(content, 8);
            lessonCard(content, curriculum.lessons.get(item.index + 1));
        }
        if (item.index > 0) {
            space(content, 8);
            button(content, "Previous lesson", accent, tint, () -> open(curriculum.lessons.get(item.index - 1)));
        }
        ScrollView current = scroll;
        int position = preferences.getInt("position:" + item.id, 0);
        if (position > 0) {
            current.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                        int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    current.removeOnLayoutChangeListener(this);
                    current.scrollTo(0, dp(position));
                }
            });
        }
    }

    private void settings() {
        header("Reading settings", true);
        LinearLayout content = page();
        content.addView(heading("Appearance", 25, ink));
        space(content, 8);
        for (String value : new String[]{"Device", "Light", "Dark"}) option(content, "theme", value, "Device");
        space(content, 18);
        content.addView(heading("Lesson text size", 25, ink));
        copy(content, "Your Android text size still applies.", 15, muted);
        space(content, 8);
        for (String value : new String[]{"Standard", "Large", "Extra large"}) option(content, "size", value, "Standard");
    }

    private void option(LinearLayout parent, String key, String value, String defaultValue) {
        boolean selected = preferences.getString(key, defaultValue).equals(value);
        Button option = button(parent, value + (selected ? " · Selected" : ""), selected ? accent : ink,
                selected ? tint : panel, () -> {
                    preferences.edit().putString(key, value).apply();
                    render();
                });
        option.setSelected(selected);
        space(parent, 8);
    }

    private void openReference(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "No browser is available to open this reference.", Toast.LENGTH_LONG).show();
        }
    }

    private void section(LinearLayout parent, String title, String explanation) {
        parent.addView(heading(title, 20, ink));
        String size = preferences.getString("size", "Standard");
        copy(parent, explanation, size.equals("Extra large") ? 23 : size.equals("Large") ? 20 : 17, ink);
        if (!title.equals("In simple words")) space(parent, 20);
    }

    private int completed(List<Lesson> lessons) {
        int count = 0;
        for (Lesson item : lessons) if (isRead(item)) count++;
        return count;
    }

    private boolean isRead(Lesson item) { return preferences.getBoolean("read:" + item.id, false); }
    private boolean isSaved(Lesson item) { return preferences.getBoolean("saved:" + item.id, false); }

    private void lessonCard(LinearLayout parent, Lesson item) {
        card(parent, isRead(item) ? "✓" : null, item.title,
                item.stage.title + (isRead(item) ? " · Read" : ""), () -> open(item));
    }

    private void card(LinearLayout parent, String badge, String title, String description, Runnable action) {
        LinearLayout card = row();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.setMinimumHeight(dp(64));
        card.setBackground(ripple(panel, 14, border));
        if (badge != null) {
            TextView number = text(badge, 14, accent, true);
            number.setPadding(dp(8), dp(6), dp(8), dp(6));
            number.setBackground(shape(tint, 8, 0));
            number.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(WRAP, WRAP);
            size.setMarginEnd(dp(12));
            card.addView(number, size);
        }
        LinearLayout labels = column();
        labels.addView(text(title, 17, ink, true));
        labels.addView(text(description, 14, muted, false));
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        card.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1));
        card.addView(new Icon("forward", accent), new LinearLayout.LayoutParams(dp(20), dp(24)));
        String prefix = badge != null && !badge.equals("✓") ? "Stage " + badge + ". " : "";
        interactive(card, prefix + title + ". " + description, action);
        parent.addView(card, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void navigation() {
        divider(root);
        LinearLayout nav = row();
        nav.setPadding(dp(4), dp(4), dp(4), dp(4));
        nav.setBackgroundColor(panel);
        root.addView(nav);
        for (String name : TABS) {
            boolean selected = name.equals(screen);
            LinearLayout tab = column();
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(2), dp(4), dp(2), dp(4));
            tab.setMinimumHeight(dp(56));
            tab.setBackground(ripple(selected ? tint : panel, 14, 0));
            int color = selected ? accent : muted;
            tab.addView(new Icon(name, color), new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView label = text(name, 12, color, true);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(label);
            tab.setSelected(selected);
            interactive(tab, name, () -> tab(name));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, MATCH, 1);
            size.setMargins(dp(2), 0, dp(2), 0);
            nav.addView(tab, size);
        }
    }

    private View iconButton(String name, String label, Runnable action) {
        Icon icon = new Icon(name, accent);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        icon.setBackground(ripple(tint, 14, 0));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        interactive(icon, label, action);
        return icon;
    }

    private void interactive(View view, String label, Runnable action) {
        view.setFocusable(true);
        view.setContentDescription(label);
        view.setOnClickListener(target -> action.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
    }

    private Button button(LinearLayout parent, String title, int color, int background, Runnable action) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(title);
        view.setTextColor(color);
        view.setTextSize(15);
        view.setMinHeight(dp(48));
        view.setPadding(dp(14), dp(8), dp(14), dp(8));
        view.setBackground(ripple(background, 12, 0));
        if (action != null) view.setOnClickListener(target -> action.run());
        parent.addView(view, new LinearLayout.LayoutParams(MATCH, WRAP));
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() { return new LinearLayout(this); }

    private TextView text(String value, float size, int color, boolean medium) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (medium) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    private TextView heading(String value, float size, int color) {
        TextView view = text(value, size, color, true);
        if (Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true);
        if (size >= 24) view.setTypeface(Typeface.create("serif", Typeface.BOLD));
        return view;
    }

    private void copy(LinearLayout parent, String value, float size, int color) {
        TextView view = text(value, size, color, false);
        view.setLineSpacing(dp(3), 1.13f);
        parent.addView(view);
    }

    private void space(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(MATCH, dp(height)));
    }

    private void divider(LinearLayout parent) {
        View view = new View(this);
        view.setBackgroundColor(border);
        parent.addView(view, new LinearLayout.LayoutParams(MATCH, dp(1)));
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private StateListDrawable focusBackground(int color, int radius, int stroke) {
        GradientDrawable focus = shape(color, radius, 0);
        focus.setStroke(dp(2), accent);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focus);
        states.addState(new int[]{}, shape(color, radius, stroke));
        return states;
    }

    private RippleDrawable ripple(int color, int radius, int stroke) {
        int overlay = color == VIOLET || dark ? 0x44FFFFFF : 0x284D35B4;
        return new RippleDrawable(ColorStateList.valueOf(overlay), focusBackground(color, radius, stroke),
                shape(WHITE, radius, 0));
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private final class Icon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;
        private final int color;
        Icon(String name, int color) {
            super(MainActivity.this);
            this.name = name;
            this.color = color;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int size = Math.min(Math.min(getWidth(), getHeight()), dp(name.equals("steps") ? 64 : 24));
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24f, size / 24f);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.7f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
            switch (name) {
                case "Learn":
                    path(canvas, 3, 19, 3, 6, 7, 4, 12, 6, 17, 4, 21, 6, 21, 19, 17, 17, 12, 19, 7, 17, 3, 19);
                    canvas.drawLine(12, 6, 12, 19, paint); break;
                case "Roadmap":
                    path(canvas, 6, 5, 17, 5, 17, 12, 7, 12, 7, 19, 17, 19);
                    canvas.drawCircle(4, 5, 2, paint); canvas.drawCircle(19, 19, 2, paint); break;
                case "Glossary":
                    canvas.drawCircle(10, 10, 5.5f, paint); canvas.drawLine(14, 14, 20, 20, paint); break;
                case "Saved": path(canvas, 6, 4, 18, 4, 18, 20, 12, 16, 6, 20, 6, 4); break;
                case "back": path(canvas, 15, 5, 8, 12, 15, 19); break;
                case "forward": path(canvas, 9, 5, 16, 12, 9, 19); break;
                case "settings":
                    path(canvas, 4, 7, 20, 7); path(canvas, 4, 17, 20, 17);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(9, 7, 2.5f, paint); canvas.drawCircle(15, 17, 2.5f, paint); break;
                case "steps":
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(LAVENDER);
                    path(canvas, 2, 20, 2, 16, 8, 16, 8, 12, 14, 12, 14, 8, 20, 8, 20, 20, 2, 20);
                    paint.setColor(GOLD);
                    path(canvas, 20, 0, 21, 3, 24, 4, 21, 5, 20, 8, 19, 5, 16, 4, 19, 3, 20, 0);
                    break;
            }
            canvas.restore();
        }
        private void path(Canvas canvas, float... coordinates) {
            Path path = new Path();
            path.moveTo(coordinates[0], coordinates[1]);
            for (int i = 2; i < coordinates.length; i += 2) path.lineTo(coordinates[i], coordinates[i + 1]);
            canvas.drawPath(path, paint);
        }
    }
}
