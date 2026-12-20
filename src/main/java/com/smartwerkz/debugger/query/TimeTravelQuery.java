package com.smartwerkz.debugger.query;

import java.util.Collection;

import com.smartwerkz.debugger.dao.DebuggerDao;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;

/**
 * Formalizes the time-travel questions one asks of a recorded session, on
 * top of plain JPQL (see {@link DebuggerDao}). No custom DSL - just the
 * queries that matter:
 *
 * <ul>
 * <li>"At the moment method M ran with local L == V, what was variable X?"
 * -> {@link #resolveVariableAtMoment}</li>
 * <li>"When did variable X first become visible?"
 * -> {@link #findFirstStepWithVariable}</li>
 * </ul>
 *
 * Because every recorded step snapshots ALL stack frames (issue #6), a
 * variable is usually answerable from the moment's own step record; the
 * nearest-preceding-step fallback only kicks in for variables that were not
 * yet visible at that point (e.g. a local declared on a later line).
 */
public class TimeTravelQuery {

	private DebuggerDao debuggerDao;

	public void setDebuggerDao(DebuggerDao debuggerDao) {
		this.debuggerDao = debuggerDao;
	}

	/**
	 * The earliest recorded STEP of the run at which the named method was
	 * executing while the named variable (in any stack frame) held the
	 * given value. Null if no such moment exists.
	 */
	public DStep findMoment(Long runId, String methodName, String varName,
			String varValue) {
		java.util.List<DStep> steps = debuggerDao
				.findStepsWhereVariableEquals(runId, methodName, varName,
						varValue);
		return steps.isEmpty() ? null : steps.get(0);
	}

	/**
	 * The nearest step at or before {@code stepId} in which the named
	 * variable was visible. Null if it never appeared before that point -
	 * e.g. a local that is declared on a later line.
	 */
	public DVariable findNearestVisibleVariable(Long runId, Long stepId,
			String varName) {
		java.util.List<DStep> steps = debuggerDao.findStepsWithVariableUpTo(
				runId, stepId, varName);
		if (steps.isEmpty()) {
			return null;
		}
		return variableByName(steps.get(0), varName);
	}

	/**
	 * The earliest step of the run in which the named variable became
	 * visible, or null if it never was.
	 */
	public DStep findFirstStepWithVariable(Long runId, String varName) {
		return debuggerDao.findFirstStepWithVariable(runId, varName);
	}

	/**
	 * Answers the canonical question: at the moment {@code methodName} ran
	 * with {@code condVar == condValue}, what was {@code targetVar}?
	 *
	 * Returns the DVariable from the moment's step record if visible there,
	 * otherwise from the nearest preceding step, otherwise null (meaning
	 * the variable did not exist / was not yet initialized at that moment).
	 */
	public DVariable resolveVariableAtMoment(Long runId, String methodName,
			String condVar, String condValue, String targetVar) {
		DStep moment = findMoment(runId, methodName, condVar, condValue);
		if (moment == null) {
			return null;
		}
		DVariable direct = variableByName(moment, targetVar);
		if (direct != null) {
			return direct;
		}
		return findNearestVisibleVariable(runId, moment.getId(), targetVar);
	}

	private DVariable variableByName(DStep step, String varName) {
		Collection<DVariable> variables = debuggerDao
				.findVariablesForStep(step.getId());
		for (DVariable variable : variables) {
			if (varName.equals(variable.getName())) {
				return variable;
			}
		}
		return null;
	}

}