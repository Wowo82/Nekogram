package tw.nekomimi.nekogram.translator;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * AI 大模型翻译的本机配置。与 Nagram 的 LLM 设置对齐，只保留常用项。
 */
public class LLMConfig {

    private static final SharedPreferences preferences =
            ApplicationLoader.applicationContext.getSharedPreferences("nekollm", Context.MODE_PRIVATE);

    public static int getProvider() {
        return preferences.getInt("llmProvider", LLMTranslator.PROVIDER_OPENAI);
    }

    public static void setProvider(int value) {
        preferences.edit().putInt("llmProvider", value).apply();
    }

    public static int getApiFormat() {
        return preferences.getInt("llmApiFormat", LLMTranslator.API_FORMAT_OPENAI_CHAT);
    }

    public static void setApiFormat(int value) {
        preferences.edit().putInt("llmApiFormat", value).apply();
    }

    public static String getApiUrl() {
        return preferences.getString("llmApiUrl", "");
    }

    public static void setApiUrl(String value) {
        preferences.edit().putString("llmApiUrl", value == null ? "" : value.trim()).apply();
    }

    public static String getApiKeys() {
        return preferences.getString("llmApiKeys", "");
    }

    public static void setApiKeys(String value) {
        preferences.edit().putString("llmApiKeys", value == null ? "" : value.trim()).apply();
    }

    public static String getModel() {
        return preferences.getString("llmModel", "");
    }

    public static void setModel(String value) {
        preferences.edit().putString("llmModel", value == null ? "" : value.trim()).apply();
    }

    public static String getSystemPrompt() {
        return preferences.getString("llmSystemPrompt", "");
    }

    public static void setSystemPrompt(String value) {
        preferences.edit().putString("llmSystemPrompt", value == null ? "" : value.trim()).apply();
    }

    public static String getPrompt() {
        return preferences.getString("llmPrompt", "");
    }

    public static void setPrompt(String value) {
        preferences.edit().putString("llmPrompt", value == null ? "" : value.trim()).apply();
    }

    public static String getTemperature() {
        return preferences.getString("llmTemperature", "0.7");
    }

    public static void setTemperature(String value) {
        preferences.edit().putString("llmTemperature", value == null ? "0.7" : value.trim()).apply();
    }

    public static boolean isUseContext() {
        return preferences.getBoolean("llmUseContext", true);
    }

    public static void setUseContext(boolean value) {
        preferences.edit().putBoolean("llmUseContext", value).apply();
    }
}
