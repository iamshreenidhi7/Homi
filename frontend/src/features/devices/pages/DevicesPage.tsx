import { useMemo, useState } from 'react';
import { Lightbulb, Plus } from 'lucide-react';
import type { Device } from '@/api/contract';
import { Banner, Button, Card, EmptyState, ErrorState, Fab, LoadingState, PageHeader, SectionHeading, SkeletonCards, Toggle, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { DEVICE_TYPE_ICONS } from '@/components/icons';
import { PageMenu } from '@/components/PageMenu';
import { NotificationBell } from '@/features/notifications';
import { errorMessage } from '@/lib/errors/messages';
import { useDevices, useSetDeviceState } from '../api/queries';
import { DeviceFormSheet } from '../components/DeviceFormSheet';
import styles from '../components/devices.module.css';

export const SIMULATED_NOTICE = 'These are simulated devices for demonstration. No real appliances are controlled.';

/** S28 Smart Home (simulated, D1 recommendation A). */
export function DevicesPage() {
  const toast = useToast();
  const devices = useDevices();
  const setState = useSetDeviceState();
  const [adding, setAdding] = useState(false);

  const rooms = useMemo(() => {
    const map = new Map<string, Device[]>();
    (devices.data ?? []).forEach((d) => map.set(d.room, [...(map.get(d.room) ?? []), d]));
    return Array.from(map.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  }, [devices.data]);

  const toggle = (d: Device, isOn: boolean) =>
    setState.mutate(
      { id: d.id, isOn },
      {
        onSuccess: () => toast.show({ message: `${d.room} ${d.name.toLowerCase()} turned ${isOn ? 'on' : 'off'}`, tone: 'success' }),
        onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
      },
    );

  return (
    <div className={page.container}>
      <PageHeader
        title="Smart Home"
        actions={
          <>
            <NotificationBell />
            <PageMenu />
          </>
        }
        primaryAction={
          <Button variant="primary" icon={Plus} onClick={() => setAdding(true)}>
            Add device
          </Button>
        }
      />
      <Banner tone="info">{SIMULATED_NOTICE}</Banner>
      {devices.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-6)' }}>
            <SkeletonCards count={6} />
          </div>
        </LoadingState>
      ) : devices.error ? (
        <ErrorState title="Couldn't load devices" reason={errorMessage(devices.error)} onRetry={() => void devices.refetch()} />
      ) : rooms.length === 0 ? (
        <EmptyState
          icon={Lightbulb}
          title="No devices yet."
          description="Add a pretend light, fan or plug to try schedules."
          action={
            <Button variant="primary" icon={Plus} onClick={() => setAdding(true)}>
              Add device
            </Button>
          }
        />
      ) : (
        rooms.map(([room, list], i) => (
          <section key={room} className={styles.group} aria-labelledby={`room-${i}`}>
            <SectionHeading id={`room-${i}`} title={room} count={list.length} first />
            <ul className={styles.grid}>
              {list.map((d) => {
                const Icon = DEVICE_TYPE_ICONS[d.type];
                return (
                  <Card key={d.id} as="li" to={`/devices/${d.id}`} linkLabel={`${d.name}, ${d.room}`} className={d.isOn ? styles.on : undefined}>
                    <div className={styles.tile}>
                      <span className={styles.icon}>
                        <Icon size={22} strokeWidth={1.75} aria-hidden />
                      </span>
                      <span className={styles.tileText}>
                        <span className="t-strong">{d.name}</span>
                        <span className="t-small t-secondary">{d.isOn ? 'On' : 'Off'}</span>
                      </span>
                      <span style={{ position: 'relative', zIndex: 1 }}>
                        <Toggle bare label={`${d.name} in ${d.room}`} checked={d.isOn} onChange={(on) => toggle(d, on)} />
                      </span>
                    </div>
                  </Card>
                );
              })}
            </ul>
          </section>
        ))
      )}
      <Fab label="Add device" onClick={() => setAdding(true)} />
      <DeviceFormSheet open={adding} onOpenChange={setAdding} rooms={rooms.map(([r]) => r)} />
    </div>
  );
}
