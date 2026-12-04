package team.anonyms.athletelink.profileservice.dto.service.kafka;

import team.anonyms.athletelink.profileservice.entity.User;

import java.util.UUID;

/** Chat Service's copy of a user's message policy; sent when a user is created and when the policy changes. */
public record ProfileUpdate(
        String type,
        UUID userId,
        User.MessagePolicy messagePolicy
) {
    public static final String TYPE = "PROFILE_CHANGED";

    public ProfileUpdate(UUID userId, User.MessagePolicy messagePolicy) {
        this(TYPE, userId, messagePolicy);
    }
}
