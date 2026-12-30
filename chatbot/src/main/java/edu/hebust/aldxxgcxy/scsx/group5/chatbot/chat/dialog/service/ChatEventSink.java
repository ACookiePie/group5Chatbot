package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

/** 对话事件输出抽象：生产环境写 SSE，测试可直接收集事件。 */
public interface ChatEventSink {

    void send(String event, Object data);

    void complete();

    boolean isClosed();

    void setDisconnectListener(Runnable listener);
}
