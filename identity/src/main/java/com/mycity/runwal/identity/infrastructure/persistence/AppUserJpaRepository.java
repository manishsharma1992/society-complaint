package com.mycity.runwal.identity.infrastructure.persistence;

import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AppUserJpaRepository extends JpaRepository<AppUserJpaEntity, Long> {

    Optional<AppUserJpaEntity> findByPhone(String phone);

    List<AppUserJpaEntity> findByStatusAndClaimSocietyIdOrderByCreatedAt(UserStatus status, long claimSocietyId);

    @Query("""
            select distinct u from AppUserJpaEntity u join u.roles r
            where r.role = :role and r.societyId = :societyId and u.status = :status
            order by u.name""")
    List<AppUserJpaEntity> findWithRole(@Param("role") Role role, @Param("societyId") long societyId,
                                        @Param("status") UserStatus status);

    /** For this transaction: how alike a name must be for {@code <%}. The default, 0.6, misses "Manesh" for Manish. */
    @Query(value = "select set_config('pg_trgm.word_similarity_threshold', '0.4', true)", nativeQuery = true)
    String allowMisspeltNames();

    /** {@code <%} and not word_similarity() in the condition: only the operator can use the index. */
    @Query(value = """
            select u.* from identity.app_user u
            where (:name operator(public.<%) u.name or u.name ilike :pattern)
              and u.status = 'ACTIVE'
              and exists (select 1 from identity.user_role r
                          where r.user_id = u.id and r.role = :role and r.society_id = :societyId)
            order by public.word_similarity(:name, u.name) desc, u.name, u.id
            limit :limit""", nativeQuery = true)
    List<AppUserJpaEntity> findWithRoleByName(@Param("role") String role, @Param("societyId") long societyId,
                                              @Param("name") String name, @Param("pattern") String pattern,
                                              @Param("limit") int limit);

    List<AppUserJpaEntity> findByCommitteeSocietyIdAndStatusOrderByName(long societyId, UserStatus status);

    List<AppUserJpaEntity> findByPlatformOwnerTrueAndStatusOrderById(UserStatus status);

    @Query(value = "select nextval('identity.app_user_id_seq')", nativeQuery = true)
    long nextId();
}
