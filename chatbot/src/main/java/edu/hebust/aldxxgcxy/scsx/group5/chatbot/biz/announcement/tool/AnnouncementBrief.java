package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.announcement.tool;

import lombok.Data;

@Data
public class AnnouncementBrief {

    private Long id;
    private String title;
    private String content;
    private Integer pinned;
    private String startTime;
    private String endTime;
}