import type { ReactNode } from 'react';
import { Card, LinkButton } from '@/design-system';
import styles from './dashboard.module.css';

interface DashCardProps {
  id: string;
  title: string;
  link?: { to: string; label: string };
  /** Replaces the link, e.g. an "Add task" button. */
  action?: ReactNode;
  /** Rows reach the card's edges, for lists of ticks. */
  flush?: boolean;
  children: ReactNode;
}

/** A titled section of the dashboard (DESIGN §15.2). */
export function DashCard({ id, title, link, action, flush, children }: DashCardProps) {
  return (
    <Card as="section" aria-labelledby={id} flush={flush}>
      <div className={`${styles.card} ${flush ? styles.flushCard : ''}`}>
        <div className={styles.cardHead}>
          <h2 id={id} className="t-h3">
            {title}
          </h2>
          {action ??
            (link ? (
              <LinkButton variant="ghost" size="sm" to={link.to}>
                {link.label}
              </LinkButton>
            ) : null)}
        </div>
        {children}
      </div>
    </Card>
  );
}
