package team.anonyms.athletelink.profileservice.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.profileservice.dto.service.kafka.FriendsChange;
import team.anonyms.athletelink.profileservice.dto.service.kafka.ProfileUpdate;
import team.anonyms.athletelink.profileservice.dto.service.kafka.UserToCreate;
import team.anonyms.athletelink.profileservice.dto.service.kafka.UserToDelete;
import team.anonyms.athletelink.profileservice.dto.service.kafka.UserToUpdate;
import team.anonyms.athletelink.profileservice.dto.service.user.UserPublicServiceDto;
import team.anonyms.athletelink.profileservice.dto.service.user.UserServiceDto;
import team.anonyms.athletelink.profileservice.dto.service.user.UserToUpdateServiceDto;
import team.anonyms.athletelink.profileservice.entity.Ban;
import team.anonyms.athletelink.profileservice.entity.Friend;
import team.anonyms.athletelink.profileservice.entity.User;
import team.anonyms.athletelink.profileservice.entity.UserAndFriendId;
import team.anonyms.athletelink.profileservice.exception.EntityAlreadyExistsException;
import team.anonyms.athletelink.profileservice.repository.BanRepository;
import team.anonyms.athletelink.profileservice.repository.FriendRepository;
import team.anonyms.athletelink.profileservice.repository.UserRepository;

import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class UserService {
    private final KafkaProducerService kafkaProducerService;
    private final UserRepository userRepository;
    private final BanRepository banRepository;
    private final FriendRepository friendRepository;

    public static Integer countUserAge(User user) {
        return Period.between(user.getBirthdate(), LocalDate.now()).getYears();
    }

    public UserServiceDto me(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(
                () -> new EntityNotFoundException("User was not found; id=" + userId)
        );

        return new UserServiceDto(
                userId,
                user.getRole(),
                user.getNickname(),
                user.getName(),
                user.getSurname(),
                user.getEmail(),
                user.getIsVerified(),
                user.getMessagePolicy(),
                countUserAge(user),
                user.getBirthdate(),
                user.getRegistrationDate()
        );
    }

    public List<UserPublicServiceDto> getUsersByUserIds(List<UUID> userIds) {
        List<UserPublicServiceDto> usersToReturn = new LinkedList<>();

        List<User> usersFound = userRepository.findAllById(userIds);
        for (User user : usersFound) {
            usersToReturn.add(
                    new UserPublicServiceDto(
                            user.getId(),
                            user.getRole(),
                            user.getNickname(),
                            user.getName(),
                            user.getSurname(),
                            user.getIsVerified(),
                            user.getMessagePolicy(),
                            countUserAge(user),
                            user.getRegistrationDate()
                    )
            );
        }

        return usersToReturn;
    }

    public void createUser(UserToCreate userToCreate) {
        if (userRepository.existsById(userToCreate.userId())) {
            return;
        }

        userRepository.save(
                User.builder()
                        .id(userToCreate.userId())
                        .role(userToCreate.role())
                        .nickname(userToCreate.nickname())
                        .name(userToCreate.name())
                        .surname(userToCreate.surname())
                        .birthdate(userToCreate.birthdate())
                        .email(userToCreate.email())
                        .isVerified(userToCreate.isVerified())
                        .registrationDate(userToCreate.registrationDate())
                        .messagePolicy(User.MessagePolicy.EVERYBODY)
                        .build()
        );
        kafkaProducerService.sendProfileUpdate(
                new ProfileUpdate(userToCreate.userId(), User.MessagePolicy.EVERYBODY)
        );
    }

    public void deleteUser(UserToDelete userToDelete) {
        // the database drops the user's friendships with them, so Chat Service is told about each one
        List<UserAndFriendId> friendships = friendRepository.findAllByMember(userToDelete.userId()).stream()
                .map(Friend::getId)
                .toList();

        userRepository.deleteById(userToDelete.userId());

        friendships.forEach(friendship -> kafkaProducerService.sendFriendsChange(
                new FriendsChange(FriendsChange.FriendChangeType.DELETE, friendship.userId(), friendship.friendId())
        ));
    }

    @Transactional
    public void updateUser(UserToUpdate userToUpdate) {
        User userUpdated = userRepository.findById(userToUpdate.userId()).orElseThrow(
                () -> new EntityNotFoundException("User not found; id=" + userToUpdate.userId())
        );

        userUpdated.setRole(userToUpdate.role());
        userUpdated.setEmail(userToUpdate.email());
        userUpdated.setIsVerified(userToUpdate.isVerified());

        if (userToUpdate.isBanned()) {
            banRepository.save(Ban.builder().user(userUpdated).build());
        } else {
            banRepository.deleteById(userUpdated.getId());
        }
    }

    public void updateUser(UserToUpdateServiceDto dto) {
        User userToUpdate = userRepository.findById(dto.userId()).orElseThrow(
                () -> new EntityNotFoundException("User not found; id=" + dto.userId())
        );

        // keeping one's own nickname is not a conflict
        if (userRepository.findByNickname(dto.nickname())
                .filter(owner -> !owner.getId().equals(dto.userId()))
                .isPresent()) {
            throw new EntityAlreadyExistsException(
                    "User with this nickname already exists; nickname=" + dto.nickname()
            );
        }

        userToUpdate.setNickname(dto.nickname());
        userToUpdate.setName(dto.name());
        userToUpdate.setSurname(dto.surname());
        userToUpdate.setBirthdate(dto.birthdate());

        if (!dto.messagePolicy().equals(userToUpdate.getMessagePolicy())) {
            userToUpdate.setMessagePolicy(dto.messagePolicy());

            kafkaProducerService.sendProfileUpdate(
                    new ProfileUpdate(userToUpdate.getId(), userToUpdate.getMessagePolicy())
            );
        }

        userRepository.save(userToUpdate);
    }
}
