package tw.nekomimi.nekogram.helpers;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogRadioCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import tw.nekomimi.nekogram.NekoConfig;

/**
 * 自定义 API 选择器（移植自 Nagram 的“自定义 API”设置）。
 *
 * <p>提供四种模式：不使用自定义 API、Telegram Android、Telegram Android X、手动输入。
 * 保存后必须重启进程才会生效，因为 {@code ConnectionsManager} 在
 * {@code ApplicationLoader.onCreate} 中已经用旧凭据完成了初始化。
 */
public class CustomApiHelper {

    private CustomApiHelper() {
    }

    public static String getName(int type) {
        switch (type) {
            case NekoConfig.API_TELEGRAM_ANDROID:
                return "Telegram Android";
            case NekoConfig.API_TELEGRAM_ANDROID_X:
                return "Telegram Android X";
            case NekoConfig.API_MANUAL:
                return LocaleController.getString(R.string.CustomApiManual)
                        + " (" + NekoConfig.getCustomAppId() + ")";
            case NekoConfig.API_DEFAULT:
            default:
                return LocaleController.getString(R.string.CustomApiNone);
        }
    }

    public static void showSelector(BaseFragment fragment) {
        final Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        final CharSequence[] labels = new CharSequence[]{
                LocaleController.getString(R.string.CustomApiNone),
                "Telegram Android",
                "Telegram Android X",
                LocaleController.getString(R.string.CustomApiManual)
        };
        final int current = NekoConfig.getCustomApiType();

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);

        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            DialogRadioCell cell = new DialogRadioCell(context, true);
            cell.setText(labels[i], i == current, i != labels.length - 1);
            cell.setOnClickListener(v -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                if (index == NekoConfig.API_MANUAL) {
                    showManualInput(fragment);
                } else {
                    NekoConfig.setCustomApiType(index);
                    showRestartDialog(fragment);
                }
            });
            container.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.CustomApi));
        builder.setView(container);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        holder[0] = dialog;
        fragment.showDialog(dialog);
    }

    private static void showManualInput(BaseFragment fragment) {
        final Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(4), AndroidUtilities.dp(24), 0);

        TextView desc = new TextView(context);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        desc.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, fragment.getResourceProvider()));
        desc.setText(LocaleController.getString(R.string.CustomApiDesc));
        container.addView(desc, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        EditTextBoldCursor idEdit = makeInput(fragment, context,
                LocaleController.getString(R.string.CustomApiId),
                NekoConfig.getCustomAppId() == 0 ? "" : String.valueOf(NekoConfig.getCustomAppId()), true);
        container.addView(idEdit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        EditTextBoldCursor hashEdit = makeInput(fragment, context,
                LocaleController.getString(R.string.CustomApiHash),
                NekoConfig.getCustomAppHash() == null ? "" : NekoConfig.getCustomAppHash(), false);
        container.addView(hashEdit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.CustomApiManual));
        builder.setView(container);
        builder.setPositiveButton(LocaleController.getString(R.string.Save), (dialog, which) -> {
            int newId = 0;
            try {
                newId = Integer.parseInt(idEdit.getText().toString().trim());
            } catch (Exception ignore) {
            }
            String newHash = hashEdit.getText().toString().trim();
            if ((newId == 0) != newHash.isEmpty()) {
                BulletinFactory.of(fragment)
                        .createErrorBulletin(LocaleController.getString(R.string.CustomApiInvalid)).show();
                return;
            }
            NekoConfig.setCustomApi(newId, newHash);
            showRestartDialog(fragment);
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        fragment.showDialog(builder.create());
        idEdit.requestFocus();
    }

    private static EditTextBoldCursor makeInput(BaseFragment fragment, Context context, String hint, String value, boolean numeric) {
        EditTextBoldCursor edit = new EditTextBoldCursor(context);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, fragment.getResourceProvider()));
        edit.setHintText(hint);
        edit.setHintColor(Theme.getColor(Theme.key_dialogTextHint, fragment.getResourceProvider()));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, fragment.getResourceProvider()));
        edit.setCursorSize(AndroidUtilities.dp(20));
        edit.setCursorWidth(1.5f);
        edit.setBackground(null);
        edit.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, fragment.getResourceProvider()),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, fragment.getResourceProvider()),
                Theme.getColor(Theme.key_text_RedRegular, fragment.getResourceProvider()));
        if (numeric) {
            edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        }
        edit.setText(value);
        return edit;
    }

    public static void showRestartDialog(BaseFragment fragment) {
        final Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.CustomApi));
        builder.setMessage(LocaleController.getString(R.string.CustomApiRestart));
        builder.setPositiveButton(LocaleController.getString(R.string.CustomApiRestartNow), (dialog, which) -> restartApp(context));
        builder.setNegativeButton(LocaleController.getString(R.string.CustomApiRestartLater), null);
        fragment.showDialog(builder.create());
    }

    private static void restartApp(Context context) {
        try {
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent,
                        PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                if (alarmManager != null) {
                    alarmManager.set(AlarmManager.RTC, System.currentTimeMillis() + 300, pendingIntent);
                }
            }
        } catch (Exception ignore) {
        }
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(0);
    }
}
