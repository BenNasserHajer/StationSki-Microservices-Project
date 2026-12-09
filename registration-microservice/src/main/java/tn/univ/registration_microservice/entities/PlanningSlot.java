package tn.univ.registration_microservice.entities;

import lombok.Getter;
import lombok.Setter;
import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity @Getter @Setter
public class PlanningSlot implements Serializable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Course course;
    @ManyToOne(optional = false)
    private Instructor instructor;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private int maxCapacity;
    @Enumerated(EnumType.STRING)
    private SlotStatus status;
}
