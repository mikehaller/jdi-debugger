package com.smartwerkz.debugger.model;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.ManyToOne;

@Entity
public class DClassLoader extends DBase {

	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	/**
	 * Class Type @ HashCode.
	 */
	private String instanceId;

	@ManyToOne
	private DRun run;

	public Long getId() {
		return id;
	}

	public String getInstanceId() {
		return instanceId;
	}

	public DRun getRun() {
		return run;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public void setInstanceId(String instanceId) {
		this.instanceId = instanceId;
	}

	public void setRun(DRun run) {
		this.run = run;
	}

}
