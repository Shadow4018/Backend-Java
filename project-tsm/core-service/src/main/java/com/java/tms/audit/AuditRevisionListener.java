package com.java.tms.audit;

import org.hibernate.envers.RevisionListener;

/**
 * Lab 11, task 4: called by Envers for every new revision; stores the current actor in it.
 * Instantiated by Hibernate (not by Spring), therefore it uses the static {@link AuditorResolver}.
 */
public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        ((AuditRevision) revisionEntity).setUsername(AuditorResolver.currentAuditor());
    }
}
