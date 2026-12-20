package com.smartwerkz.debugger.model;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;

@Entity
public class DVariable extends DBase {

	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	private String name;

	@ManyToOne
	@JoinColumn(name = "RUN_ID", nullable = false)
	private DRun run;

	@ManyToOne
	@JoinColumn(name = "STEP_ID", nullable = false)
	private DStep step;

	private String typeName;
	private String value;

	/**
	 * Stack frame this variable was observed in: 0 = topmost frame,
	 * 1 = its caller, and so on.
	 */
	private Integer frameDepth;

	public Integer getFrameDepth() {
		return frameDepth;
	}

	public void setFrameDepth(Integer frameDepth) {
		this.frameDepth = frameDepth;
	}

	public DStep getStep() {
		return step;
	}

	public void setStep(DStep step) {
		this.step = step;
	}

	public String getTypeName() {
		return typeName;
	}

	public void setTypeName(String typeName) {
		this.typeName = typeName;
	}

	public String getValue() {
		return value;
	}

	public void setValue(String value) {
		this.value = value;
	}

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
