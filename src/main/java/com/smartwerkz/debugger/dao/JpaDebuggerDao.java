package com.smartwerkz.debugger.dao;

import java.util.Collection;
import java.util.List;

import javax.persistence.Query;

import org.springframework.transaction.annotation.Transactional;

import com.smartwerkz.debugger.model.DVariable;

public class JpaDebuggerDao extends JpaBaseDao implements DebuggerDao {

	@Override
	@Transactional
	public Collection<DVariable> findVariablesForStep(Long stepId) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ DVariable.class.getName() + " x WHERE x.step.id = :stepId");
		query.setParameter("stepId", stepId);
		List resultList = query.getResultList();
		for (Object object : resultList) {
			System.out.println("Object:" + object);
		}
		return resultList;
	}

}
