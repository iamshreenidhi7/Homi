import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { CalendarClock, Pencil, Plus, Trash2 } from 'lucide-react';
import type { DeviceSchedule } from '@/api/contract';
import {
  Banner,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  InlineError,
  LinkButton,
  ListContainer,
  ListRow,
  LoadMore,
  LoadingState,
  OverflowMenu,
  PageHeader,
  SectionHeading,
  SkeletonRows,
  Toggle,
  useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { DEVICE_TYPE_ICONS } from '@/components/icons';
import { errorMessage } from '@/lib/errors/messages';
import { WEEKDAY_CODES, WEEKDAY_LABELS } from '@/lib/format/dates';
import { DEVICE_TYPE_LABELS, refFirstName } from '@/lib/format/labels';
import { formatInstantTime, formatRelativeInstant, formatTime } from '@/lib/format/time';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useDeleteDevice, useDevice, useDeviceLog, useSchedules, useSetDeviceState, useToggleSchedule } from '../api/queries';
import { DeviceFormSheet } from '../components/DeviceFormSheet';
import { ScheduleSheet } from '../components/ScheduleSheet';
import styles from '../components/devices.module.css';
import { SIMULATED_NOTICE } from './DevicesPage';

function daysLabel(s: DeviceSchedule) {
  if (s.weekdays.length === 7) return 'Every day';
  if (s.weekdays.length === 5 && !s.weekdays.includes('SAT') && !s.weekdays.includes('SUN')) return 'Weekdays';
  return WEEKDAY_CODES.filter((d) => s.weekdays.includes(d))
    .map((d) => WEEKDAY_LABELS[d])
    .join(', ');
}

/** S29 Device detail: large toggle, schedules, activity log. */
export function DeviceDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const { device, isPending, error, refetch, data } = useDevice(id);
  const schedules = useSchedules(id);
  const log = useDeviceLog(id);
  const setState = useSetDeviceState();
  const toggleSchedule = useToggleSchedule(id);
  const del = useDeleteDevice();
  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [scheduleSheet, setScheduleSheet] = useState<{ open: boolean; schedule: DeviceSchedule | null }>({ open: false, schedule: null });

  if (isPending)
    return (
      <div className={page.container}>
        <PageHeader title="Device" back="/devices" />
        <LoadingState>
          <SkeletonRows count={5} />
        </LoadingState>
      </div>
    );
  if (error)
    return (
      <div className={page.container}>
        <PageHeader title="Device" back="/devices" />
        <ErrorState title="Couldn't load this device" reason={errorMessage(error)} onRetry={() => void refetch()} />
      </div>
    );
  if (!device)
    return (
      <div className={page.container}>
        <PageHeader title="Device" back="/devices" />
        <ErrorState
          kind="notFound"
          title="This device was removed."
          action={
            <LinkButton variant="secondary" to="/devices">
              Back to Smart Home
            </LinkButton>
          }
        />
      </div>
    );

  const Icon = DEVICE_TYPE_ICONS[device.type];
  const rooms = Array.from(new Set((data ?? []).map((d) => d.room)));

  return (
    <div className={page.container}>
      <PageHeader
        title={device.name}
        subtitle={`${device.room} · ${DEVICE_TYPE_LABELS[device.type]}`}
        back="/devices"
        actions={
          <OverflowMenu
            label="Device options"
            items={[
              { label: 'Edit device', icon: Pencil, onSelect: () => setEditing(true) },
              { label: 'Delete device', icon: Trash2, danger: true, onSelect: () => setConfirmDelete(true) },
            ]}
          />
        }
      />
      <Banner tone="info">{SIMULATED_NOTICE}</Banner>
      <div style={{ marginTop: 'var(--space-6)' }}>
        <Card as="section" aria-label="Device state">
          <div className={styles.state}>
            <span className={`${styles.stateIcon} ${device.isOn ? styles.stateOn : ''}`}>
              <Icon size={32} strokeWidth={1.5} aria-hidden />
            </span>
            <div style={{ flex: 1 }}>
              <p className="t-h3" style={{ margin: 0 }}>
                {device.isOn ? 'On' : 'Off'}
              </p>
              {device.lastChangedAt ? (
                <p className="t-small t-secondary" style={{ margin: 0 }}>
                  {formatRelativeInstant(device.lastChangedAt)}
                  {device.lastChangedBy ? ` by ${refFirstName(device.lastChangedBy)}` : ''}
                </p>
              ) : null}
            </div>
            <Toggle
              bare
              label={`${device.name} power`}
              checked={device.isOn}
              onChange={(isOn) => setState.mutate({ id: device.id, isOn }, { onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) })}
            />
          </div>
        </Card>
      </div>

      <section style={{ marginTop: 'var(--space-8)' }} aria-labelledby="schedules-h">
        <SectionHeading
          id="schedules-h"
          title="Schedules"
          count={schedules.data?.length}
          first
          action={
            <Button variant="ghost" size="sm" icon={Plus} disabled={(schedules.data?.length ?? 0) >= 10} onClick={() => setScheduleSheet({ open: true, schedule: null })}>
              Add schedule
            </Button>
          }
        />
        {schedules.isPending ? (
          <SkeletonRows count={2} />
        ) : schedules.error ? (
          <InlineError message="Couldn't load schedules." onRetry={() => void schedules.refetch()} />
        ) : schedules.data.length === 0 ? (
          <EmptyState icon={CalendarClock} title="No schedules yet." description="Turn this device on or off automatically at set times." headingLevel={3} />
        ) : (
          <ListContainer>
            {schedules.data.map((s) => (
              <ListRow
                key={s.id}
                title={
                  <button type="button" className="row-title-button" onClick={() => setScheduleSheet({ open: true, schedule: s })}>
                    {`${s.turnOn ? 'Turn on' : 'Turn off'} at ${formatTime(s.timeOfDay)}`}
                  </button>
                }
                meta={[daysLabel(s), !s.active ? 'Paused' : s.nextRunAt ? `Next run ${formatInstantTime(s.nextRunAt)}` : null]}
                trailing={<span style={{ position: 'relative', zIndex: 1 }}><Toggle bare label={`Schedule at ${formatTime(s.timeOfDay)} active`} checked={s.active} onChange={(active) => toggleSchedule.mutate({ id: s.id, active }, { onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) })} /></span>}
              />
            ))}
          </ListContainer>
        )}
      </section>

      <section style={{ marginTop: 'var(--space-8)' }} aria-labelledby="log-h">
        <SectionHeading id="log-h" title="Activity" first />
        {log.isPending ? (
          <SkeletonRows count={3} />
        ) : !log.data ? (
          <InlineError message="Couldn't load activity." onRetry={() => void log.refetch()} />
        ) : log.data.items.length === 0 ? (
          <p className="t-small t-secondary">No activity yet.</p>
        ) : (
          <ListContainer>
            {log.data.items.map((e) => (
              <ListRow
                key={e.createdAt + String(e.isOn)}
                title={`Turned ${e.isOn ? 'on' : 'off'}`}
                meta={[formatRelativeInstant(e.createdAt), e.source === 'SCHEDULE' ? 'By schedule' : e.user ? `By ${refFirstName(e.user)}` : null]}
              />
            ))}
          </ListContainer>
        )}
        {log.data ? <LoadMore {...loadMoreProps(log)} /> : null}
      </section>

      <DeviceFormSheet open={editing} onOpenChange={setEditing} device={device} rooms={rooms} />
      <ScheduleSheet deviceId={device.id} open={scheduleSheet.open} schedule={scheduleSheet.schedule} onOpenChange={(open) => setScheduleSheet((s) => ({ ...s, open }))} />
      <ConfirmDialog
        open={confirmDelete}
        onOpenChange={setConfirmDelete}
        title={`Delete “${device.name}”?`}
        description="Its schedules and activity log are removed too."
        confirmLabel="Delete device"
        tone="danger"
        loading={del.isPending}
        onConfirm={() =>
          del.mutate(device.id, {
            onSuccess: () => {
              toast.show({ message: 'Device deleted', tone: 'success' });
              navigate('/devices', { replace: true });
            },
            onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
          })
        }
      />
    </div>
  );
}
