package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.Topic;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository {
    Optional<Assignment> assignment(UUID workspaceId, UUID id, boolean lock);
    List<Assignment> assignments(UUID workspaceId, boolean publishedOnly);
    Assignment save(UUID workspaceId, Assignment assignment);
    void retire(UUID workspaceId, Assignment assignment);
    List<Topic> topics(UUID workspaceId);
    boolean addTopic(UUID workspaceId, Topic topic);
    boolean topicInUse(UUID workspaceId, Topic topic);
    boolean removeTopic(UUID workspaceId, Topic topic);
}
