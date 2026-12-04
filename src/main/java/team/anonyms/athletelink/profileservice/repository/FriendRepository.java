package team.anonyms.athletelink.profileservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.anonyms.athletelink.profileservice.entity.Friend;
import team.anonyms.athletelink.profileservice.entity.UserAndFriendId;

import java.util.List;
import java.util.UUID;

@Repository
public interface FriendRepository extends JpaRepository<Friend, UserAndFriendId> {
    /** A friendship is stored once, in either direction. */
    @Query("SELECT f FROM Friend f WHERE f.id.userId = :userId OR f.id.friendId = :userId")
    List<Friend> findAllByMember(@Param("userId") UUID userId);
}
