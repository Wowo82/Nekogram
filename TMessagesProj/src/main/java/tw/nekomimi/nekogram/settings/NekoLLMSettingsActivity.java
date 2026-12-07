package tw.nekomimi.nekogram.settings;

import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.Locale;

import tw.nekomimi.nekogram.helpers.PopupHelper;
import tw.nekomimi.nekogram.translator.LLMConfig;
import tw.nekomimi.nekogram.translator.LLMTranslator;

/** AI 大模型翻译的设置页：服务商、接口、密钥、模型、提示词。 */
public class NekoLLMSettingsActivity extends BaseNekoSettingsActivity {

    private final int providerRow = rowId++;
    private final int apiFormatRow = rowId++;
    private final int apiUrlRow = rowId++;
    private final int apiKeyRow = rowId++;
    private final int modelRow = rowId++;
    private final int promptRow = rowId++;
    private final int systemPromptRow = rowId++;
    private final int temperatureRow = rowId++;
    private final int useContextRow = rowId++;
    private final int testRow = rowId++;

    private static final int[] PROVIDERS = new int[]{
            LLMTranslator.PROVIDER_OPENAI, LLMTranslator.PROVIDER_GEMINI, LLMTranslator.PROVIDER_GROQ,
            LLMTranslator.PROVIDER_DEEPSEEK, LLMTranslator.PROVIDER_XAI, LLMTranslator.PROVIDER_ZHIPUAI,
            LLMTranslator.PROVIDER_MISTRAL, LLMTranslator.PROVIDER_OPENROUTER, LLMTranslator.PROVIDER_QWEN,
            LLMTranslator.PROVIDER_MOONSHOT, LLMTranslator.PROVIDER_SILICONFLOW, LLMTranslator.PROVIDER_CUSTOM
    };

    private static final int[] API_FORMATS = new int[]{
            LLMTranslator.API_FORMAT_OPENAI_CHAT, LLMTranslator.API_FORMAT_OPENAI_RESPONSE,
            LLMTranslator.API_FORMAT_ANTHROPIC, LLMTranslator.API_FORMAT_CUSTOM
    };

    private ArrayList<String> providerNames() {
        ArrayList<String> names = new ArrayList<>();
        names.add("OpenAI");
        names.add("Gemini");
        names.add("Groq");
        names.add("DeepSeek");
        names.add("xAI");
        names.add("智谱 GLM");
        names.add("Mistral");
        names.add("OpenRouter");
        names.add("通义千问");
        names.add("Moonshot");
        names.add("SiliconFlow");
        names.add(LocaleController.getString(R.string.LLMProviderCustom));
        return names;
    }

    private ArrayList<String> apiFormatNames() {
        ArrayList<String> names = new ArrayList<>();
        names.add(LocaleController.getString(R.string.LLMApiFormatOpenAIChat));
        names.add(LocaleController.getString(R.string.LLMApiFormatOpenAIResponse));
        names.add(LocaleController.getString(R.string.LLMApiFormatAnthropic));
        names.add(LocaleController.getString(R.string.LLMApiFormatCustom));
        return names;
    }

    private int providerIndex() {
        for (int i = 0; i < PROVIDERS.length; i++) {
            if (PROVIDERS[i] == LLMConfig.getProvider()) {
                return i;
            }
        }
        return 0;
    }

    private int apiFormatIndex() {
        for (int i = 0; i < API_FORMATS.length; i++) {
            if (API_FORMATS[i] == LLMConfig.getApiFormat()) {
                return i;
            }
        }
        return 0;
    }

    private boolean isCustom() {
        return LLMConfig.getProvider() == LLMTranslator.PROVIDER_CUSTOM;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.LLMProvider)));
        items.add(UItem.asButton(providerRow, LocaleController.getString(R.string.LLMProvider), providerNames().get(providerIndex())));
        if (isCustom()) {
            items.add(UItem.asButton(apiFormatRow, LocaleController.getString(R.string.LLMApiFormat), apiFormatNames().get(apiFormatIndex())));
            items.add(UItem.asButton(apiUrlRow, LocaleController.getString(R.string.LLMApiUrl), emptyValue(LLMConfig.getApiUrl())));
        }
        items.add(UItem.asShadow(LocaleController.getString(R.string.LLMApiFormatAbout)));

        items.add(UItem.asHeader(LocaleController.getString(R.string.LLMApiKey)));
        items.add(UItem.asButton(apiKeyRow, LocaleController.getString(R.string.LLMApiKey), maskKeys()));
        items.add(UItem.asButton(modelRow, LocaleController.getString(R.string.LLMModel), modelValue()));
        items.add(UItem.asShadow(LocaleController.getString(R.string.LLMApiKeyAbout)));

        items.add(UItem.asHeader(LocaleController.getString(R.string.LLMPrompt)));
        items.add(UItem.asButton(promptRow, LocaleController.getString(R.string.LLMPrompt), emptyValue(LLMConfig.getPrompt())));
        items.add(UItem.asButton(systemPromptRow, LocaleController.getString(R.string.LLMSystemPrompt), emptyValue(LLMConfig.getSystemPrompt())));
        items.add(UItem.asButton(temperatureRow, LocaleController.getString(R.string.LLMTemperature), LLMConfig.getTemperature()));
        items.add(UItem.asCheck(useContextRow, LocaleController.getString(R.string.LLMUseContext)).slug("llmUseContext").setChecked(LLMConfig.isUseContext()));
        items.add(UItem.asShadow(LocaleController.getString(R.string.LLMPromptAbout)));

        items.add(UItem.asButton(testRow, LocaleController.getString(R.string.LLMTestConnection)));
        items.add(UItem.asShadow(null));
    }

    private String emptyValue(String value) {
        return TextUtils.isEmpty(value) ? LocaleController.getString(R.string.LLMNotSet) : value;
    }

    private String modelValue() {
        final String model = LLMConfig.getModel();
        return TextUtils.isEmpty(model) ? LocaleController.getString(R.string.LLMDefaultModel) : model;
    }

    private String maskKeys() {
        final String keys = LLMConfig.getApiKeys();
        if (TextUtils.isEmpty(keys)) {
            return LocaleController.getString(R.string.LLMNotSet);
        }
        final String first = keys.split(",")[0].trim();
        if (first.length() <= 8) {
            return "****";
        }
        return first.substring(0, 4) + "..." + first.substring(first.length() - 4);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        final int id = item.id;
        if (id == providerRow) {
            PopupHelper.show(providerNames(), LocaleController.getString(R.string.LLMProvider), providerIndex(), this, view, i -> {
                LLMConfig.setProvider(PROVIDERS[i]);
                refreshRows();
            });
        } else if (id == apiFormatRow) {
            PopupHelper.show(apiFormatNames(), LocaleController.getString(R.string.LLMApiFormat), apiFormatIndex(), this, view, i -> {
                LLMConfig.setApiFormat(API_FORMATS[i]);
                refreshRows();
            });
        } else if (id == apiUrlRow) {
            showInput(LocaleController.getString(R.string.LLMApiUrl), LLMConfig.getApiUrl(), "https://api.openai.com/v1", value -> {
                LLMConfig.setApiUrl(value);
                refreshRows();
            });
        } else if (id == apiKeyRow) {
            showInput(LocaleController.getString(R.string.LLMApiKey), LLMConfig.getApiKeys(), "sk-...", value -> {
                LLMConfig.setApiKeys(value);
                refreshRows();
            });
        } else if (id == modelRow) {
            chooseModel(view);
        } else if (id == promptRow) {
            showInput(LocaleController.getString(R.string.LLMPrompt), LLMConfig.getPrompt(), LLMTranslator.DEFAULT_USER_PROMPT, value -> {
                LLMConfig.setPrompt(value);
                refreshRows();
            });
        } else if (id == systemPromptRow) {
            showInput(LocaleController.getString(R.string.LLMSystemPrompt), LLMConfig.getSystemPrompt(), LocaleController.getString(R.string.LLMSystemPromptHint), value -> {
                LLMConfig.setSystemPrompt(value);
                refreshRows();
            });
        } else if (id == temperatureRow) {
            showInput(LocaleController.getString(R.string.LLMTemperature), LLMConfig.getTemperature(), "0.0 - 2.0", value -> {
                LLMConfig.setTemperature(String.valueOf(LLMTranslator.parseTemperature(value)));
                refreshRows();
            });
        } else if (id == useContextRow) {
            LLMConfig.setUseContext(!LLMConfig.isUseContext());
            item.setChecked(LLMConfig.isUseContext());
            listView.adapter.notifyItemChanged(position, PARTIAL);
        } else if (id == testRow) {
            testConnection();
        }
    }

    /** 重新执行 fillItems 并刷新列表：仅 notifyDataSetChanged 只会复用旧的行数据。 */
    private void refreshRows() {
        if (listView == null || listView.adapter == null) {
            return;
        }
        listView.adapter.update(true);
    }

    /** 点「模型」时先向服务商拉取模型列表，拿到后弹选择框，最后一项是手动输入。 */
    private void chooseModel(View view) {
        if (getParentActivity() == null) {
            return;
        }
        if (TextUtils.isEmpty(LLMConfig.getApiKeys())) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.LLMMissingKey)).show();
            showModelInput();
            return;
        }
        if (isCustom() && TextUtils.isEmpty(LLMConfig.getApiUrl())) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.LLMMissingUrl)).show();
            return;
        }
        final AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(true);
        progressDialog.showDelayed(300);

        final boolean[] finished = {false};
        // 看门狗：拉列表同样限时，超时就提示并给手动输入，不会一直转圈
        AndroidUtilities.runOnUIThread(() -> {
            if (finished[0]) {
                return;
            }
            finished[0] = true;
            dismissQuietly(progressDialog);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error,
                    LocaleController.formatString(R.string.LLMModelsFailed, "timeout")).show();
            showModelInput();
        }, 25000);

        new Thread(() -> {
            ArrayList<String> models = null;
            String error = null;
            try {
                models = LLMTranslator.getInstance().fetchModels();
            } catch (Throwable e) {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            final ArrayList<String> finalModels = models;
            final String finalError = error;
            AndroidUtilities.runOnUIThread(() -> {
                if (finished[0]) {
                    return;
                }
                finished[0] = true;
                dismissQuietly(progressDialog);
                if (finalError != null) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error,
                            LocaleController.formatString(R.string.LLMModelsFailed, finalError)).show();
                    showModelInput();
                } else if (finalModels == null || finalModels.isEmpty()) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.info,
                            LocaleController.getString(R.string.LLMNoModels)).show();
                    showModelInput();
                } else {
                    showModelList(finalModels);
                }
            });
        }).start();
    }

    private void showModelList(ArrayList<String> models) {
        if (getParentActivity() == null) {
            return;
        }
        final ArrayList<String> entries = new ArrayList<>(models);
        entries.add(LocaleController.getString(R.string.LLMManualInput));
        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.LLMModel));
        builder.setItems(entries.toArray(new CharSequence[0]), (dialog, which) -> {
            if (which < 0 || which >= entries.size()) {
                return;
            }
            if (which == entries.size() - 1) {
                showModelInput();
            } else {
                LLMConfig.setModel(entries.get(which));
                refreshRows();
            }
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private void showModelInput() {
        showInput(LocaleController.getString(R.string.LLMModel), LLMConfig.getModel(), LocaleController.getString(R.string.LLMDefaultModel), value -> {
            LLMConfig.setModel(value);
            refreshRows();
        });
    }

    private static void dismissQuietly(AlertDialog dialog) {
        try {
            dialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    private void testConnection() {
        if (TextUtils.isEmpty(LLMConfig.getApiKeys())) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.LLMMissingKey)).show();
            return;
        }
        if (isCustom() && TextUtils.isEmpty(LLMConfig.getApiUrl())) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.LLMMissingUrl)).show();
            return;
        }
        if (getParentActivity() == null) {
            return;
        }
        final BulletinFactory factory = BulletinFactory.of(this);
        final AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(true);
        progressDialog.showDelayed(300);

        final boolean[] finished = {false};
        // 兜底看门狗：即使工作线程被 Error 打断，也不会一直转圈
        AndroidUtilities.runOnUIThread(() -> {
            if (finished[0]) {
                return;
            }
            finished[0] = true;
            try {
                progressDialog.dismiss();
            } catch (Exception ignored) {
            }
            factory.createSimpleBulletin(R.raw.error,
                    LocaleController.formatString(R.string.LLMTestFailed, "timeout")).show();
        }, 30000);

        new Thread(() -> {
            String error = null;
            try {
                LLMTranslator.getInstance().testConnection();
            } catch (Throwable e) {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            final String finalError = error;
            AndroidUtilities.runOnUIThread(() -> {
                if (finished[0]) {
                    return;
                }
                finished[0] = true;
                try {
                    progressDialog.dismiss();
                } catch (Exception ignored) {
                }
                if (finalError == null) {
                    factory.createSimpleBulletin(R.raw.contact_check,
                            LocaleController.getString(R.string.LLMTestSuccess)).show();
                } else {
                    factory.createSimpleBulletin(R.raw.error,
                            LocaleController.formatString(R.string.LLMTestFailed, finalError)).show();
                }
            });
        }).start();
    }

    private void showInput(CharSequence title, String value, CharSequence hint, Utilities.Callback<String> callback) {
        if (getParentActivity() == null) {
            return;
        }
        final EditTextBoldCursor editText = new EditTextBoldCursor(getParentActivity());
        editText.setTextSize(18);
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        editText.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourcesProvider));
        editText.setBackgroundDrawable(Theme.createEditTextDrawable(getParentActivity(), true));
        editText.setHint(hint);
        editText.setText(value == null ? "" : value);
        editText.setSelection(editText.length());
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editText.setImeOptions(EditorInfo.IME_ACTION_DONE);

        final LinearLayout container = new LinearLayout(getParentActivity());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(8), AndroidUtilities.dp(24), 0);
        container.addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourcesProvider);
        builder.setTitle(title);
        builder.setView(container);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            if (callback != null) {
                callback.run(editText.getText().toString());
            }
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.LLMTranslatorSettings);
    }
}
