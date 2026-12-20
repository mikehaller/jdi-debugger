package com.smartwerkz.debugger.model;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.ManyToOne;

@Entity
public class DStep extends DBase {

	/**
	 * SUID.
	 */
	private static final long serialVersionUID = 1L;

	private Long absolutetimestamp;
	private Long codeIndex;
	private String declaringType;
	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;
	private Integer lineNumber;
	private String methodName;
	private Long relativeTimestamp;
	@ManyToOne
	private DRun run;

	private Integer stackFrameDepth;

	/**
	 * Kind of recorded event: STEP (default), BREAKPOINT, EXCEPTION,
	 * WATCHPOINT or MONITOR_CONTENDED.
	 */
	private String eventType;

	/**
	 * Free-form detail for the event type (e.g. exception type name,
	 * watched field, monitor identity).
	 */
	private String note;

	public Long getAbsolutetimestamp() {
		return absolutetimestamp;
	}

	public Long getCodeIndex() {
		return codeIndex;
	}

	public String getDeclaringType() {
		return declaringType;
	}

	public Long getId() {
		return id;
	}

	public Integer getLineNumber() {
		return lineNumber;
	}

	public String getMethodName() {
		return methodName;
	}

	public Long getRelativeTimestamp() {
		return relativeTimestamp;
	}

	public DRun getRun() {
		return run;
	}

	public Integer getStackFrameDepth() {
		return stackFrameDepth;
	}

	public void setAbsolutetimestamp(Long absolutetimestamp) {
		this.absolutetimestamp = absolutetimestamp;
	}

	public void setCodeIndex(Long codeIndex) {
		this.codeIndex = codeIndex;
	}

	public void setDeclaringType(String declaringType) {
		this.declaringType = declaringType;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public void setLineNumber(Integer lineNumber) {
		this.lineNumber = lineNumber;
	}

	public void setMethodName(String methodName) {
		this.methodName = methodName;
	}

	public void setRelativeTimestamp(Long relativeTimestamp) {
		this.relativeTimestamp = relativeTimestamp;
	}

	public void setRun(DRun run) {
		this.run = run;
	}

	public void setStackFrameDepth(Integer stackFrameDepth) {
		this.stackFrameDepth = stackFrameDepth;
	}

	public String getEventType() {
		return eventType;
	}

	public void setEventType(String eventType) {
		this.eventType = eventType;
	}

	public String getNote() {
		return note;
	}

	public void setNote(String note) {
		this.note = note;
	}

	public String printShortLine() {
		final StringBuffer sb = new StringBuffer();
		sb.append(declaringType);
		sb.append(".");
		sb.append(methodName);
		sb.append(".");
		sb.append(lineNumber);
		return sb.toString();
	}
}
