package tn.univ.registration_microservice.entities;

import java.io.Serializable;

import jakarta.persistence.*;


import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.FieldDefaults;
@Getter
@Setter
@ToString
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level=AccessLevel.PRIVATE)
@Entity
public class Registration implements Serializable {

	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	Long numRegistration;
	int numWeek;
	@Column(nullable = false, columnDefinition = "boolean default false")
	boolean cancelled;
	@ManyToOne
	private PlanningSlot planningSlot;

	Long skierId;
	@JsonIgnore
	@ManyToOne
	Course course;

	@com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
	public Long getCourseId() { return course == null ? null : course.getNumCourse(); }
}
