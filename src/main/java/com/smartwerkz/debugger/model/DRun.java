package com.smartwerkz.debugger.model;

import java.util.Collection;

import javax.persistence.CascadeType;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;

@Entity
public class DRun extends DBase {
	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	private Long absoluteStartTimestamp;

	private Long absoluteEndTimestamp;

	private Long eventCount;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	private Collection<DRunArgument> arguments;

	public Collection<DRunArgument> getArguments() {
		return arguments;
	}

	public void setArguments(Collection<DRunArgument> arguments) {
		this.arguments = arguments;
	}

	public Long getAbsoluteStartTimestamp() {
		return absoluteStartTimestamp;
	}

	public Long getId() {
		return id;
	}

	public void setAbsoluteStartTimestamp(Long absoluteTimestamp) {
		this.absoluteStartTimestamp = absoluteTimestamp;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getAbsoluteEndTimestamp() {
		return absoluteEndTimestamp;
	}

	public void setAbsoluteEndTimestamp(Long absoluteEndTimestamp) {
		this.absoluteEndTimestamp = absoluteEndTimestamp;
	}

	public Long getEventCount() {
		return eventCount;
	}

	public void setEventCount(Long eventCount) {
		this.eventCount = eventCount;
	}
}
