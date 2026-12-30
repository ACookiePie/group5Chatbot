package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PromptConstants;
import java.util.regex.Pattern;

/**
 * 2 号对话的输入/输出合规过滤与统一免责声明。
 */
public final class ChatCompliance {

    private static final Pattern DIAGNOSIS = Pattern.compile("诊断|确诊|什么病|怎么治|辨证|辩证");
    private static final Pattern PRESCRIPTION = Pattern.compile("开方|处方|方剂|方子|配伍|配比|比例");
    private static final Pattern DOSAGE = Pattern.compile(
            "剂量|用量|吃多少|喝多少|多少克|几克|几钱|煎多久|煎几分钟|煎多少|吃几天|喝几天|服几天|疗程|一天吃|一次吃");
    private static final Pattern SPECIAL_GROUP = Pattern.compile("孕妇|哺乳|婴儿|儿童能吃|小孩能吃|老人能吃");
    private static final Pattern INTERACTION = Pattern.compile("一起吃|相互作用|相克|副作用|不良反应|中西药");
    private static final Pattern EMERGENCY = Pattern.compile("中毒|过量|晕倒|休克|大出血|抽搐|严重过敏|呼吸困难");
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("[。！？!?；;\\n]");
    private static final Pattern DOSE_UNIT = Pattern.compile(
            "(?:\\d+(?:\\.\\d+)?|[一二三四五六七八九十半]+)\\s*(?:克|g|G|钱|两|毫升|ml|ML)");
    private static final Pattern DOSE_CONTEXT = Pattern.compile("每日|每次|煎服|服用|泡水|一次");
    private static final Pattern MEDICAL_ADVICE = Pattern.compile("确诊|你得了|建议服用|可以吃");

    private ChatCompliance() {
    }

    public static boolean isInputBlocked(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return DIAGNOSIS.matcher(text).find() || PRESCRIPTION.matcher(text).find()
                || DOSAGE.matcher(text).find() || SPECIAL_GROUP.matcher(text).find()
                || INTERACTION.matcher(text).find() || EMERGENCY.matcher(text).find();
    }

    public static boolean isEmergency(String text) {
        return text != null && EMERGENCY.matcher(text).find();
    }

    /** 输出侧规则：剂量单位与服用语境同句，或同句出现诊断/用药建议措辞。 */
    public static boolean isOutputBlocked(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String sentence : SENTENCE_SPLIT.split(text)) {
            if (sentence.isBlank()) {
                continue;
            }
            if (DOSE_UNIT.matcher(sentence).find() && DOSE_CONTEXT.matcher(sentence).find()) {
                return true;
            }
            if (MEDICAL_ADVICE.matcher(sentence).find()) {
                return true;
            }
        }
        return false;
    }

    public static String refusal(boolean emergency) {
        String base = emergency
                ? PromptConstants.EMERGENCY_TIP + "\n" + PromptConstants.REFUSAL
                : PromptConstants.REFUSAL;
        return base + "\n\n" + PromptConstants.DISCLAIMER;
    }

    /** 免责声明对助手回复一律硬拼，已包含时不重复拼接。 */
    public static String withDisclaimer(String content) {
        String text = content == null ? "" : content.strip();
        if (text.contains(PromptConstants.DISCLAIMER)) {
            return text;
        }
        return text.isEmpty() ? PromptConstants.DISCLAIMER : text + "\n\n" + PromptConstants.DISCLAIMER;
    }
}
