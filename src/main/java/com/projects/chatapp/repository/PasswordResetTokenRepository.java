package com.projects.chatapp.repository;

import com.projects.chatapp.model.PasswordResetToken;
//import com.projects.chatapp.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends MongoRepository<PasswordResetToken, String>{
    Optional<PasswordResetToken> findByEmailAndPinAndUsedFalse(String email, String pin);

//    @Query("{ '$or': [ { 'expiryDate': { '$lt': ?0 } }, { 'used': true } ] }")
    long deleteByExpiryDateBeforeOrUsedIsTrue(LocalDateTime now);
}
