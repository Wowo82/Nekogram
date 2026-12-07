package tw.nekomimi.nekogram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * 每个群单独的话题显示方式，只存本机，用来覆盖群自己的 forum_tabs / forum_sidebar。
 * 与 Nagram 的 DialogConfig 对齐，只保留话题布局这一部分。
 */
public class DialogConfig {

    public static final int FORUM_LAYOUT_DEFAULT = 0;
    public static final int FORUM_LAYOUT_TABS = 1;
    public static final int FORUM_LAYOUT_LIST = 2;
    public static final int FORUM_LAYOUT_SIDEBAR = 3;

    private static final SharedPreferences preferences =
            ApplicationLoader.applicationContext.getSharedPreferences("nekodialogconfig", Context.MODE_PRIVATE);

    private static String getCustomForumTabsModeKey(long dialogId) {
        return "customForumTabsMode_" + dialogId;
    }

    public static int getCustomForumTabsMode(long dialogId) {
        return preferences.getInt(getCustomForumTabsModeKey(dialogId), FORUM_LAYOUT_DEFAULT);
    }

    public static void setCustomForumTabsMode(long dialogId, int mode) {
        final SharedPreferences.Editor editor = preferences.edit();
        if (mode == FORUM_LAYOUT_DEFAULT) {
            editor.remove(getCustomForumTabsModeKey(dialogId));
        } else {
            editor.putInt(getCustomForumTabsModeKey(dialogId), mode);
        }
        editor.apply();
    }
}
