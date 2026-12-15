package com.smartwerkz.debugger.dao;

import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

@SuppressWarnings("unchecked")
public class JpaBaseDao implements BaseDao {

	private static final Log log = LogFactory.getLog(JpaBaseDao.class);

	protected EntityManager entityManager;

	@PersistenceContext
	public void setEntityManager(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Override
	public <T> List<T> findAll(Class<?> entityClass) {
		String ql = "SELECT x FROM " + entityClass.getName() + " x ";
		Query query = entityManager.createQuery(ql);
		if (log.isTraceEnabled()) {
			log.trace("findAll query: " + ql);
		}
		return query.getResultList();
	}

	@Override
	public <T> T find(Class<?> entityClass, Long id) {
		return (T) entityManager.find(entityClass, id);
	}

	@Override
	public <T> void save(T entity) {
		entityManager.persist(entity);
	}

	@Override
	public <T> T merge(T entity) {
		return entityManager.merge(entity);
	}

	@Override
	public <T> void remove(T entity) {
		entityManager.remove(entity);
	}

	@Override
	public int count(Class<?> entityClass) {
		return findAll(entityClass).size();
	}

	@Override
	public <T> T findLatest(Class<?> entityClass) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ entityClass.getName()
				+ " x WHERE x.id = (SELECT MAX(y.id) FROM "
				+ entityClass.getName() + " y)");
		return (T) query.getSingleResult();
	}

	@Override
	public <T> T findPrevious(Class<?> entityClass, Long currentId) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ entityClass.getName()
				+ " x WHERE x.id = (SELECT MAX(y.id) FROM "
				+ entityClass.getName() + " y WHERE y.id < :currentId)");
		query.setParameter("currentId", currentId);
		return (T) query.getSingleResult();
	}

	@Override
	public <T> T findNext(Class<?> entityClass, Long currentId) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ entityClass.getName()
				+ " x WHERE x.id = (SELECT MIN(y.id) FROM "
				+ entityClass.getName() + " y WHERE y.id > :currentId)");
		query.setParameter("currentId", currentId);
		return (T) query.getSingleResult();
	}

	@Override
	public <T> T findFirst(Class<?> entityClass) {
		Query query = entityManager.createQuery("SELECT x FROM "
				+ entityClass.getName()
				+ " x WHERE x.id = (SELECT MIN(y.id) FROM "
				+ entityClass.getName() + " y)");
		return (T) query.getSingleResult();
	}

}
