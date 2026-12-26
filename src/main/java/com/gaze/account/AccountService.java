package com.gaze.account;

import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.Optional;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** Finds the Gaze account of the signed-in AuthHub user. Other modules use this instead of reading the token. */
@ApplicationScoped
public class AccountService {

    @Inject
    UserRepository users;

    @Inject
    JsonWebToken token;

    /** Empty when the person has signed in to AuthHub but has not used Gaze yet. */
    public Optional<User> findCurrentUser() {
        Optional<User> user = users.findByAuthhubId(token.getSubject());
        user.ifPresent(AccountService::refuseBlockedAccount);
        return user;
    }

    /** Creates the account the first time the person saves something. */
    @Transactional
    public User getOrCreateCurrentUser() {
        return findCurrentUser().orElseGet(this::createCurrentUser);
    }

    private User createCurrentUser() {
        users.insertIfAbsent(token.getSubject(), token.getClaim("email"));
        return findCurrentUser().orElseThrow(() -> new IllegalStateException("Account missing right after creation"));
    }

    private static void refuseBlockedAccount(User user) {
        if (!user.canUseTheApp()) {
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED, "This account cannot be used");
        }
    }
}
