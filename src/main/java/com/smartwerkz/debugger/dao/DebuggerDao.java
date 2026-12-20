package com.smartwerkz.debugger.dao;

import java.util.Collection;
import java.util.List;

import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;

public interface DebuggerDao extends BaseDao {
	Collection<DVariable> findVariablesForStep(Long stepId);

	/**
	 * Earliest-first: STEP records of the given run where the named method
	 * was executing and the named variable (in any stack frame) held the
	 * given value.
	 */
	List<DStep> findStepsWhereVariableEquals(Long runId, String methodName,
			String varName, String varValue);

	/**
	 * Nearest-first: STEP records of the given run with id {@code <=}
	 * upToStepId in which the named variable was visible.
	 */
	List<DStep> findStepsWithVariableUpTo(Long runId, Long upToStepId,
			String varName);

	/** The earliest STEP record of the run in which the named variable was
	 * visible, or null if it never was. */
	DStep findFirstStepWithVariable(Long runId, String varName);

	/** All STEP/non-STEP records of the given run, id-ordered. */
	List<DStep> findStepsForRun(Long runId);

	/** All recorded methods of the given run. */
	List<com.smartwerkz.debugger.model.DMethod> findMethodsForRun(Long runId);
}
