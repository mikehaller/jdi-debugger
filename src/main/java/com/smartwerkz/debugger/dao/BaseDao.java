package com.smartwerkz.debugger.dao;

import java.util.List;

import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)
public interface BaseDao {

	<T> List<T> findAll(Class<?> entityClass);

	<T> T find(Class<?> entityClass, Long id);

	@Transactional(readOnly = false)
	<T> void save(T entity);

	@Transactional(readOnly = false)
	<T> T merge(T entity);

	@Transactional(readOnly = false)
	<T> void remove(T entity);

	int count(Class<?> entityClass);

	<T> T findFirst(Class<?> entityClass);
	
	<T> T findLatest(Class<?> entityClass);

	<T> T findPrevious(Class<?> entityClass, Long currentId);

	<T> T findNext(Class<?> class1, Long currentId);
}
