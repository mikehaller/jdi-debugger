package com.smartwerkz.debugger.dao;

import java.util.Collection;

import com.smartwerkz.debugger.model.DVariable;

public interface DebuggerDao extends BaseDao {
	Collection<DVariable> findVariablesForStep(Long stepId);
}
