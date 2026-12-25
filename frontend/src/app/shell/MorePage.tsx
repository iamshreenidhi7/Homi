import { useState } from 'react';
import { Bell, LogOut } from 'lucide-react';
import { ConfirmDialog, ListContainer, ListRow, PageHeader } from '@/design-system';
import { page } from '@/app/layout/page';
import { useAuth } from '../providers/AuthProvider';
import { SIDEBAR_BOTTOM, SIDEBAR_MORE } from './navItems';
import styles from './MorePage.module.css';

/** DESIGN §8.5: plain list of links, then Log out as a danger ghost row. */
export function MorePage() {
  const { logout } = useAuth();
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const items = [...SIDEBAR_MORE, { to: '/notifications', label: 'Notifications', icon: Bell }, ...SIDEBAR_BOTTOM];
  return (
    <div className={page.container}>
      <PageHeader title="More" />
      <ListContainer label="More">
        {items.map((item) => {
          const Icon = item.icon;
          return <ListRow key={item.to} as="li" to={item.to} leading={<Icon size={20} strokeWidth={1.75} aria-hidden />} title={item.label} chevron />;
        })}
      </ListContainer>
      <button type="button" className={styles.logout} onClick={() => setConfirm(true)}>
        <LogOut size={20} strokeWidth={1.75} aria-hidden />
        Log out
      </button>
      <ConfirmDialog
        open={confirm}
        onOpenChange={setConfirm}
        title="Log out?"
        description="You'll need your email and password to log back in."
        confirmLabel="Log out"
        loading={busy}
        write={false}
        onConfirm={async () => {
          setBusy(true);
          await logout();
        }}
      />
    </div>
  );
}
