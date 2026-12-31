package org.example.comicbackend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "Comments")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "content")
    private String content;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "story_id")
    private Story story;

    // Chỉ lộ tên hiển thị, không lộ email/role/point của người bình luận
    @com.fasterxml.jackson.annotation.JsonProperty("authorName")
    public String getAuthorName() {
        if (user == null) return null;
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }
}