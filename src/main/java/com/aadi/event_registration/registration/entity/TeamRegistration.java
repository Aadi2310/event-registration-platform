package com.aadi.event_registration.registration.entity;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.event.entity.Event;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "team_registrations")
@Getter
@Setter
@NoArgsConstructor
public class TeamRegistration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false, unique = true)
    private Registration registration;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lead_user_id", nullable = false)
    private User leadUser;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;
    @Column(name = "member_count", nullable = false)
    private int memberCount;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "group_token", nullable = false, unique = true, length = 36)
    private String groupToken;
    @Column(name = "members_json", nullable = false, columnDefinition = "JSON")
    private String membersJson;
}
