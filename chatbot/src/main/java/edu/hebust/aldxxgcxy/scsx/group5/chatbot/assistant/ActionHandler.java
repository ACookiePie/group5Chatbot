package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

public interface ActionHandler {

    String actionType();

    String execute(PendingAction action);
}