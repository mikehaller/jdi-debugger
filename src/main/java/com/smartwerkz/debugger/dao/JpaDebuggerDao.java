package com.smartwerkz.debugger.dao;

import java.util.Collection;
import java.util.List;

import javax.persistence.Query;

import org.springframework.transaction.annotation.Transactional;

import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;

public class JpaDebuggerDao extends JpaBaseDao implements DebuggerDao {

	@Override
	@Transactional
	public Collection<DVariable> findVariablesForStep(Long stepId) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ DVariable.class.getName() + " x WHERE x.step.id = :stepId");
		query.setParameter("stepId", stepId);
		return (List) query.getResultList();
	}

	@Override
	@Transactional
	public List<DStep> findStepsWhereVariableEquals(Long runId,
			String methodName, String varName, String varValue) {
		Query query = entityManager.createQuery("SELECT DISTINCT s FROM "
				+ DStep.class.getName() + " s, " + DVariable.class.getName()
				+ " v WHERE v.step = s AND s.run.id = :runId "
				+ "AND s.methodName = :methodName AND s.eventType = 'STEP' "
				+ "AND v.name = :varName AND v.value = :varValue "
				+ "ORDER BY s.id");
		query.setParameter("runId", runId);
		query.setParameter("methodName", methodName);
		query.setParameter("varName", varName);
		query.setParameter("varValue", varValue);
		return (List) query.getResultList();
	}

	@Override
	@Transactional
	public List<DStep> findStepsWithVariableUpTo(Long runId,
			Long upToStepId, String varName) {
		Query query = entityManager.createQuery("SELECT DISTINCT s FROM "
				+ DStep.class.getName() + " s, " + DVariable.class.getName()
				+ " v WHERE v.step = s AND s.run.id = :runId "
				+ "AND v.name = :varName AND s.id <= :upToStepId "
				+ "ORDER BY s.id DESC");
		query.setParameter("runId", runId);
		query.setParameter("upToStepId", upToStepId);
		query.setParameter("varName", varName);
		return (List) query.getResultList();
	}

	@Override
	@Transactional
	public DStep findFirstStepWithVariable(Long runId, String varName) {
		Query query = entityManager.createQuery("SELECT DISTINCT s FROM "
				+ DStep.class.getName() + " s, " + DVariable.class.getName()
				+ " v WHERE v.step = s AND s.run.id = :runId "
				+ "AND v.name = :varName ORDER BY s.id");
		query.setParameter("runId", runId);
		query.setParameter("varName", varName);
		query.setMaxResults(1);
		List<DStep> result = query.getResultList();
		return result.isEmpty() ? null : result.get(0);
	}

	@Override
	@Transactional
	public List<DStep> findStepsForRun(Long runId) {
		Query query = entityManager.createQuery("SELECT s FROM "
				+ DStep.class.getName() + " s WHERE s.run.id = :runId "
				+ "ORDER BY s.id");
		query.setParameter("runId", runId);
		return (List) query.getResultList();
	}

	@Override
	@Transactional
	public List<com.smartwerkz.debugger.model.DMethod> findMethodsForRun(
			Long runId) {
		Query query = entityManager.createQuery("SELECT m FROM "
				+ com.smartwerkz.debugger.model.DMethod.class.getName()
				+ " m WHERE m.run.id = :runId");
		query.setParameter("runId", runId);
		return (List) query.getResultList();
	}

}
