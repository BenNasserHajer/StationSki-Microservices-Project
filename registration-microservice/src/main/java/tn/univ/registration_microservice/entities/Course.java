package tn.univ.registration_microservice.entities;

import java.io.Serializable;
import java.util.Set;


import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import jakarta.persistence.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level=AccessLevel.PRIVATE)
@Entity
public class Course implements Serializable {

	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	Long numCourse;
	int level;
	@Enumerated(EnumType.STRING)
	TypeCourse typeCourse;
	@Enumerated(EnumType.STRING)
	Support support;
	Float price;
	/**
	 * Legacy display value; precise scheduling is stored in PlanningSlot.
	 * @deprecated Retained for compatibility with existing data and clients; remove after migration.
	 */
	@Deprecated
	private int timeSlot;

	@JsonIgnore
	@OneToMany(mappedBy= "course")
	private Set<Registration> registrations;

}
