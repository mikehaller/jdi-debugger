package com.smartwerkz.debugger.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;

@Entity
public class DMethod extends DBase {

	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	private String name;

	private String declaringTypeName;
	// Signatures of generic/lambdified JDK classes can easily exceed 255 chars.
	@Column(length = 4000)
	private String genericSignature;
	private String returnTypeName;
	@Column(length = 4000)
	private String signature;

	@ManyToOne
	@JoinColumn(name = "RUN_ID", nullable = false)
	private DRun run;

	public String getDeclaringTypeName() {
		return declaringTypeName;
	}

	public void setDeclaringTypeName(String declaringTypeName) {
		this.declaringTypeName = declaringTypeName;
	}

	public String getGenericSignature() {
		return genericSignature;
	}

	public void setGenericSignature(String genericSignature) {
		this.genericSignature = genericSignature;
	}

	public String getReturnTypeName() {
		return returnTypeName;
	}

	public void setReturnTypeName(String returnTypeName) {
		this.returnTypeName = returnTypeName;
	}

	public String getSignature() {
		return signature;
	}

	public void setSignature(String signature) {
		this.signature = signature;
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
