package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import java.util.List;

public interface UserModelConfigProvider {

    ModelConfig load(Long userId);

    default ModelConfig load(Long userId, String requestedModel) {
        return load(userId);
    }

    /** 返回当前用户个人已勾选且平台启用的模型；返回 null 表示未使用个人选择，回退平台目录。 */
    default List<ModelInfo> chatModels(Long userId) {
        return null;
    }

    /** 当前用户个人选择的默认模型；未使用个人选择时返回 null。 */
    default String chatDefaultModel(Long userId) {
        return null;
    }
}