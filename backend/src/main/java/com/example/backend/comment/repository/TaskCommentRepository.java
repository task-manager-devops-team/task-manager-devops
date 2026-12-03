package com.example.backend.comment.repository;

import com.example.backend.comment.domain.TaskComment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    /** Du plus ancien au plus récent, comme une conversation. */
    List<TaskComment> findByTask_IdOrderByIdAsc(Long taskId);

    /** US9 : les commentaires d'un membre retiré restent, avec son nom mais sans lien vers son compte. */
    @Modifying
    @Query("update TaskComment c set c.author = null where c.author.id = :userId")
    int detachAuthor(@Param("userId") Long userId);
}
