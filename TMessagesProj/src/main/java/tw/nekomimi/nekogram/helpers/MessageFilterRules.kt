package tw.nekomimi.nekogram.helpers

import android.text.TextUtils
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.messenger.FileLog
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import tw.nekomimi.nekogram.NekoConfig
import java.util.UUID
import java.util.regex.Pattern

/**
 * 消息过滤规则的数据模型 + 持久化 + 匹配引擎（移植自 Nnngram）。
 *
 * 存储: 以 JSON 数组字符串形式存在 [NekoConfig.filterRules]。
 * 规则被 Pattern.compile 后缓存, 规则变更时 invalidate 并发通知刷新开启的聊天.
 */
object MessageFilterRules {

    /** 命中时消息动作. ord 决定优先级 (大优先): HIDE > COLLAPSE > SPOILER > NONE. */
    const val ACTION_NONE = 0
    const val ACTION_SPOILER = 1
    const val ACTION_COLLAPSE = 2
    const val ACTION_HIDE = 3

    /** 匹配维度. */
    const val MATCH_REGEX = 0        // 对 messageText/caption 做正则 find
    const val MATCH_CONTAINS = 1     // 朴素包含 (大小写敏感 flag 控制)
    const val MATCH_SENDER_ID = 2    // 发件人 peer id
    const val MATCH_VIA_BOT = 3      // 通过 inline bot 发送. matchValue 空/"*" = 任意, 数字 = 特定 bot id

    data class Rule(
        val id: String,
        val matchType: Int,
        val matchValue: String,
        val action: Int,
        val enabled: Boolean = true,
        val caseInsensitive: Boolean = false,
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("matchType", matchType)
            put("matchValue", matchValue)
            put("action", action)
            put("enabled", enabled)
            put("caseInsensitive", caseInsensitive)
        }

        companion object {
            @JvmStatic
            fun fromJson(o: JSONObject): Rule = Rule(
                id = o.optString("id", UUID.randomUUID().toString()),
                matchType = o.optInt("matchType", MATCH_REGEX),
                matchValue = o.optString("matchValue", ""),
                action = o.optInt("action", ACTION_HIDE),
                enabled = o.optBoolean("enabled", true),
                caseInsensitive = o.optBoolean("caseInsensitive", false),
            )
        }
    }

    private data class Compiled(val rule: Rule, val pattern: Pattern?)

    @Volatile
    private var cache: List<Compiled>? = null

    private fun compiled(): List<Compiled> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val list = loadRaw().mapNotNull { r ->
                if (!r.enabled || r.matchValue.isEmpty()) return@mapNotNull null
                val p: Pattern? = when (r.matchType) {
                    MATCH_REGEX -> runCatching {
                        val flags = if (r.caseInsensitive) Pattern.CASE_INSENSITIVE else 0
                        Pattern.compile(r.matchValue, flags)
                    }.getOrNull()
                    else -> null
                }
                if (r.matchType == MATCH_REGEX && p == null) null else Compiled(r, p)
            }
            cache = list
            return list
        }
    }

    /** 从 SharedPreferences 读出原始规则列表. */
    @JvmStatic
    fun loadRaw(): List<Rule> {
        val json = NekoConfig.filterRules
        if (json.isEmpty() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val out = ArrayList<Rule>(arr.length())
            for (i in 0 until arr.length()) out.add(Rule.fromJson(arr.getJSONObject(i)))
            out
        }.onFailure { FileLog.e("MessageFilterRules load failed", it) }.getOrDefault(emptyList())
    }

    /** 写回规则并通知 UI 刷新. */
    @JvmStatic
    fun save(rules: List<Rule>) {
        val arr = JSONArray()
        rules.forEach { arr.put(it.toJson()) }
        NekoConfig.setFilterRules(arr.toString())
        invalidate()
    }

    @JvmStatic
    fun invalidate() {
        cache = null
        // 全局实例给设置页/会话列表用, 各 account 实例给 ChatActivity 用.
        NotificationCenter.getGlobalInstance().postNotificationName(
            NotificationCenter.messageFilterRulesChanged
        )
        for (a in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            NotificationCenter.getInstance(a).postNotificationName(
                NotificationCenter.messageFilterRulesChanged
            )
        }
    }

    /**
     * 把一段文本作为「包含」规则加入过滤器（文本选择菜单的「屏蔽」用）.
     * @return 新规则；若已存在等价的忽略大小写包含规则则返回 null.
     */
    @JvmStatic
    fun addContainsRule(text: String, action: Int): Rule? {
        val needle = text.trim()
        if (needle.isEmpty()) return null
        val rules = loadRaw().toMutableList()
        val duplicated = rules.any {
            it.matchType == MATCH_CONTAINS && it.caseInsensitive && it.matchValue.equals(needle, ignoreCase = true)
        }
        if (duplicated) return null
        val rule = Rule(
            id = UUID.randomUUID().toString(),
            matchType = MATCH_CONTAINS,
            matchValue = needle,
            action = action,
            enabled = true,
            caseInsensitive = true,
        )
        rules.add(0, rule)
        save(rules)
        return rule
    }

    /** 是否有启用的规则（用于快速短路）. */
    @JvmStatic
    fun hasEnabledRules(): Boolean = compiled().isNotEmpty()

    /**
     * 给定消息字段, 返回应执行的动作.
     * 多规则命中时取优先级最高 (HIDE > COLLAPSE > SPOILER).
     */
    @JvmStatic
    fun match(messageText: CharSequence?, caption: CharSequence?, senderId: Long, viaBotId: Long, viaBotName: String?): Int {
        val rules = compiled()
        if (rules.isEmpty()) return ACTION_NONE
        val hasViaBot = viaBotId != 0L || !viaBotName.isNullOrEmpty()
        var best = ACTION_NONE
        for (c in rules) {
            val hit = when (c.rule.matchType) {
                MATCH_REGEX -> {
                    val p = c.pattern ?: continue
                    (messageText != null && p.matcher(messageText).find()) ||
                        (caption != null && p.matcher(caption).find())
                }
                MATCH_CONTAINS -> {
                    val needle = c.rule.matchValue
                    val ci = c.rule.caseInsensitive
                    containsText(messageText, needle, ci) || containsText(caption, needle, ci)
                }
                MATCH_SENDER_ID -> {
                    val target = c.rule.matchValue.toLongOrNull() ?: continue
                    senderId == target
                }
                MATCH_VIA_BOT -> {
                    if (!hasViaBot) false
                    else {
                        val raw = c.rule.matchValue.trim()
                        if (raw.isEmpty() || raw == "*") true
                        else raw.toLongOrNull() == viaBotId
                    }
                }
                else -> false
            }
            if (hit && c.rule.action > best) best = c.rule.action
            if (best == ACTION_HIDE) break
        }
        return best
    }

    private fun containsText(src: CharSequence?, needle: String, ci: Boolean): Boolean {
        if (src == null || needle.isEmpty()) return false
        if (!ci) return TextUtils.indexOf(src, needle) >= 0
        val s = src.toString().lowercase()
        return s.contains(needle.lowercase())
    }
}
