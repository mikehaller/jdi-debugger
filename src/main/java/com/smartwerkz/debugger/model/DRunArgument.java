package com.smartwerkz.debugger.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;

@Entity
public class DRunArgument extends DBase {
	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@ManyToOne
	@JoinColumn(name="RUN_ID", nullable=false)
	private DRun dRun;
	private String key;

	/** Classpath-style values can be long; keep well beyond the 255 default. */
	@Column(length = 4000)
	private String value;

	public DRun getDRun() {
		return dRun;
	}

	public void setDRun(DRun run) {
		dRun = run;
	}

	public String getKey() {
		return key;
	}

	public void setKey(String key) {
		this.key = key;
	}

	public String getValue() {
		return value;
	}

	public void setValue(String value) {
		this.value = value;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}
}
