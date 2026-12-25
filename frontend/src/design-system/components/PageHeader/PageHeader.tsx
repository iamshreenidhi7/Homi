import { useEffect, type ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { IconButton } from '../IconButton';
import { useScrolled } from '../../hooks/useScrollDirection';
import styles from './PageHeader.module.css';

export interface PageHeaderProps {
  title: string;
  /** Overrides the document title ("Pantry · HOMI"); defaults to `title` (DESIGN §13.3). */
  documentTitle?: string;
  subtitle?: ReactNode;
  /** Shows a back button that returns to the previous screen (DESIGN §8.6). */
  back?: boolean | string;
  /** Up to 2 icon buttons on the right. */
  actions?: ReactNode;
  /** Tablet and desktop: the primary "Add …" button (mobile uses the FAB, DESIGN §7.3). */
  primaryAction?: ReactNode;
  /** Filter row, tabs or date strip below the title. */
  children?: ReactNode;
}

/** Sticky page header with H1, actions and an optional row below (DESIGN §7.22). One H1 per page. */
export function PageHeader({ title, documentTitle, subtitle, back, actions, primaryAction, children }: PageHeaderProps) {
  const navigate = useNavigate();
  const scrolled = useScrolled();

  useEffect(() => {
    document.title = `${documentTitle ?? title} · HOMI`;
  }, [title, documentTitle]);

  return (
    <header className={`${styles.header} ${scrolled ? styles.scrolled : ''}`}>
      <div className={styles.row}>
        {back ? (
          <IconButton
            className={styles.back}
            icon={ArrowLeft}
            label="Back"
            onClick={() => {
              if (typeof back === 'string' && window.history.length <= 2) navigate(back);
              else navigate(-1);
            }}
          />
        ) : null}
        <div className={styles.titles}>
          <h1 className={`t-h1 ${styles.title}`}>{title}</h1>
          {subtitle ? <p className={styles.subtitle}>{subtitle}</p> : null}
        </div>
        {actions || primaryAction ? (
          <div className={styles.actions}>
            {actions}
            {primaryAction ? <span className={styles.primary}>{primaryAction}</span> : null}
          </div>
        ) : null}
      </div>
      {children ? <div className={styles.below}>{children}</div> : null}
    </header>
  );
}
