package com.projects.chatapp.repository;

import com.projects.chatapp.model.ChatRoom;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface ChatRoomRepository extends MongoRepository<ChatRoom, String> {
    @Query("{ 'participantIds': ?0 }")
    Optional<ChatRoom> findByParticipantIds(List<String> participantIds);

    /*
      * db.chatRoom.find(
          { "participantIds": "u101" }
        ).sort(
          { "lastMessageTimestamp": -1 }
        )

    * */
    List<ChatRoom> findByParticipantIdsContainsOrderByLastMessageTimestampDesc(String userId);
}
