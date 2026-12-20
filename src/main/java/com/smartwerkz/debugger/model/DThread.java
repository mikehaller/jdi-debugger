package com.smartwerkz.debugger.model;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;

@Entity
public class DThread extends DBase {

	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	private String name;

	@ManyToOne
	@JoinColumn(name="RUN_ID", nullable=false)
	private DRun run;

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public DRun getRun() {
		return run;
	}

	public void setRun(DRun run) {
		this.run = run;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

}
