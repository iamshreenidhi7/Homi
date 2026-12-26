import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { BellOff } from 'lucide-react';
import type { Cuisine, Diet, NotificationType } from '@/api/contract';
import {
  Banner,
  Button,
  Card,
  ChipGroup,
  ConfirmDialog,
  FilterChip,
  InlineError,
  InputChip,
  LinkButton,
  PageHeader,
  PasswordField,
  SkeletonRows,
  TextField,
  Toggle,
  useToast,
} from '@/design-system';
import { FieldGroup } from '@/components/forms/FieldGroup';
import { page } from '@/app/layout/page';
import { useAuth, useMe } from '@/app/providers/AuthProvider';
import { PasswordRules, passwordValid } from '@/features/auth';
import { useHousehold, useRules, useStaples, useUpdateHousehold, useUpdateRules, useUpdateStaples } from '@/features/household';
import { IngredientPicker } from '@/features/pantry';
import { AlexaControls } from '@/features/voice';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { CUISINE_LABELS, DIET_LONG_LABELS, NOTIFICATION_TYPE_LABELS } from '@/lib/format/labels';
import { enablePush, pushPermission, pushSupported, type PushPermission } from '@/lib/push/push';
import { useChangePassword, useNotificationSettings, useUpdateMe, useUpdateNotificationSettings } from '../api/queries';
import { DeleteAccountDialog } from '../components/DeleteAccountDialog';
import styles from './SettingsPage.module.css';

/** S32 Settings (DESIGN §15.10): one column of sections; owner-only sections at the end. */
export function SettingsPage() {
  const me = useMe();
  const { logout } = useAuth();
  const isOwner = me.role === 'OWNER';
  const [confirmLogout, setConfirmLogout] = useState(false);
  return (
    <div className={page.container}>
      <PageHeader title="Settings" />
      <div className={styles.sections}>
        <ProfileSection />
        <PasswordSection />
        <FoodSection editable={isOwner} />
        <BriefingSection />
        <NotificationsSection />
        <AlexaSection />
        {isOwner ? <StaplesSection /> : null}
        {isOwner ? <RulesSection /> : null}
        <DeleteAccountSection />
        <div>
          <Button variant="dangerGhost" onClick={() => setConfirmLogout(true)}>
            Log out
          </Button>
        </div>
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          <a href="/food/credits.html" target="_blank" rel="noreferrer">
            Food photo credits
          </a>
        </p>
      </div>
      <ConfirmDialog
        open={confirmLogout}
        onOpenChange={setConfirmLogout}
        title="Log out of HOMI?"
        description="You'll need your email and password to come back."
        confirmLabel="Log out"
        write={false}
        onConfirm={() => void logout()}
      />
    </div>
  );
}

function Section({ id, title, description, children }: { id: string; title: string; description?: ReactNode; children: ReactNode }) {
  return (
    <Card as="section" aria-labelledby={id}>
      <div className={styles.section}>
        <div>
          <h2 id={id} className="t-h3" style={{ margin: 0 }}>
            {title}
          </h2>
          {description ? (
            <p className="t-small t-secondary" style={{ margin: 'var(--space-1) 0 0' }}>
              {description}
            </p>
          ) : null}
        </div>
        {children}
      </div>
    </Card>
  );
}

/** DR-03, ADR 0013. An owner with other members has to hand over the household first. */
function DeleteAccountSection() {
  const me = useMe();
  const household = useHousehold();
  const [open, setOpen] = useState(false);
  const mustTransfer = me.role === 'OWNER' && (household.data?.members.length ?? 1) > 1;
  return (
    <Section
      id="delete-account-h"
      title="Delete account"
      description={mustTransfer ? `You own ${me.household?.name ?? 'this household'}. Make another member the owner before you delete your account.` : 'Deletes your account and your personal data for good.'}
    >
      <div>
        {mustTransfer ? (
          <LinkButton to="/household">Go to Household</LinkButton>
        ) : (
          <Button variant="dangerGhost" onClick={() => setOpen(true)}>
            Delete account
          </Button>
        )}
      </div>
      <DeleteAccountDialog open={open} onOpenChange={setOpen} />
    </Section>
  );
}

function ProfileSection() {
  const me = useMe();
  const toast = useToast();
  const update = useUpdateMe();
  const [name, setName] = useState(me.name);
  const [error, setError] = useState<string>();
  const submit = (e: FormEvent) => {
    e.preventDefault();
    const n = name.trim();
    if (!n) return setError('Enter your name');
    if (n.length > 80) return setError('Keep your name under 80 characters');
    update.mutate({ name: n }, { onSuccess: () => toast.show({ message: 'Profile saved', tone: 'success' }), onError: (err) => toast.show({ message: errorMessage(err), tone: 'error' }) });
  };
  return (
    <Section id="profile-h" title="Profile">
      <form className={styles.form} onSubmit={submit} noValidate>
        <TextField
          label="Name"
          autoComplete="name"
          maxLength={80}
          value={name}
          onChange={(e) => {
            setName(e.target.value);
            setError(undefined);
          }}
          error={error}
        />
        <TextField label="Email" value={me.email} readOnly helper="Email can't be changed yet." />
        <div className={styles.actions}>
          <Button type="submit" variant="secondary" loading={update.isPending} disabled={name.trim() === me.name}>
            Save profile
          </Button>
        </div>
      </form>
    </Section>
  );
}

function PasswordSection() {
  const toast = useToast();
  const change = useChangePassword();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [errors, setErrors] = useState<{ current?: string; next?: string }>({});
  const submit = (e: FormEvent) => {
    e.preventDefault();
    const errs: typeof errors = {};
    if (!current) errs.current = 'Enter your current password';
    if (!passwordValid(next)) errs.next = 'Use at least 8 characters with a letter and a number';
    setErrors(errs);
    if (Object.keys(errs).length) return;
    change.mutate(
      { currentPassword: current, newPassword: next },
      {
        onSuccess: () => {
          setCurrent('');
          setNext('');
          toast.show({ message: 'Password changed. Other devices were signed out.', tone: 'success' });
        },
        onError: (err) => {
          // API.md doesn't name the wrong-current-password error; accept a 401 or a field error on currentPassword.
          const fields = isApiError(err) ? err.fieldErrors : [];
          if (isApiError(err) && (err.status === 401 || fields.some((f) => f.field === 'currentPassword'))) setErrors({ current: "That password isn't right" });
          else if (fields.some((f) => f.field === 'newPassword')) setErrors({ next: 'Use at least 8 characters with a letter and a number' });
          else toast.show({ message: errorMessage(err), tone: 'error' });
        },
      },
    );
  };
  return (
    <Section id="password-h" title="Password" description="Changing it signs you out on your other devices.">
      <form className={styles.form} onSubmit={submit} noValidate>
        <PasswordField label="Current password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} error={errors.current} />
        <PasswordField label="New password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} error={errors.next} aria-describedby="new-pw-rules" />
        <PasswordRules value={next} id="new-pw-rules" />
        <div className={styles.actions}>
          <Button type="submit" variant="secondary" loading={change.isPending}>
            Change password
          </Button>
        </div>
      </form>
    </Section>
  );
}

function FoodSection({ editable }: { editable: boolean }) {
  const toast = useToast();
  const household = useHousehold();
  const update = useUpdateHousehold();
  const h = household.data;
  const save = (patch: { dietaryPreference?: Diet | null; preferredCuisines?: Cuisine[] }) =>
    h && update.mutate({ ...patch, version: h.version }, { onSuccess: () => toast.show({ message: 'Saved', tone: 'success' }), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) });
  return (
    <Section id="food-h" title="Food preferences" description={editable ? 'Recipes are filtered and ranked for the whole household.' : 'Set by the household owner. Recipes are filtered with these.'}>
      {household.isPending ? (
        <SkeletonRows count={2} leading={false} />
      ) : household.error || !h ? (
        <InlineError message="Couldn't load food preferences." onRetry={() => void household.refetch()} />
      ) : (
        <>
          <FieldGroup legend="Diet">
            <ChipGroup label="Diet">
              {(Object.keys(DIET_LONG_LABELS) as Diet[]).map((d) =>
                editable ? (
                  <FilterChip key={d} label={DIET_LONG_LABELS[d]} selected={h.dietaryPreference === d} onToggle={() => save({ dietaryPreference: h.dietaryPreference === d ? null : d })} />
                ) : h.dietaryPreference === d ? (
                  <span key={d} className="t-body">
                    {DIET_LONG_LABELS[d]}
                  </span>
                ) : null,
              )}
              {!editable && !h.dietaryPreference ? <span className="t-body t-secondary">No preference</span> : null}
            </ChipGroup>
          </FieldGroup>
          <FieldGroup legend="Cuisines">
            <ChipGroup label="Cuisines">
              {(Object.keys(CUISINE_LABELS) as Cuisine[]).map((c) =>
                editable ? (
                  <FilterChip
                    key={c}
                    label={CUISINE_LABELS[c]}
                    selected={h.preferredCuisines.includes(c)}
                    onToggle={() => save({ preferredCuisines: h.preferredCuisines.includes(c) ? h.preferredCuisines.filter((x) => x !== c) : [...h.preferredCuisines, c] })}
                  />
                ) : null,
              )}
              {!editable ? <span className="t-body">{h.preferredCuisines.length ? h.preferredCuisines.map((c) => CUISINE_LABELS[c]).join(', ') : 'Any cuisine'}</span> : null}
            </ChipGroup>
          </FieldGroup>
        </>
      )}
    </Section>
  );
}

function BriefingSection() {
  const me = useMe();
  const toast = useToast();
  const update = useUpdateMe();
  const [time, setTime] = useState(me.briefingTime.slice(0, 5));
  useEffect(() => setTime(me.briefingTime.slice(0, 5)), [me.briefingTime]);
  return (
    <Section id="briefing-h" title="Morning briefing" description="Your daily summary shows on Home from this time.">
      <form
        className={styles.inlineForm}
        onSubmit={(e) => {
          e.preventDefault();
          if (!time) return;
          update.mutate({ briefingTime: time }, { onSuccess: () => toast.show({ message: 'Briefing time saved', tone: 'success' }), onError: (err) => toast.show({ message: errorMessage(err), tone: 'error' }) });
        }}
      >
        <TextField label="Briefing time" type="time" value={time} onChange={(e) => setTime(e.target.value)} />
        <Button type="submit" variant="secondary" loading={update.isPending} disabled={!time || time === me.briefingTime.slice(0, 5)}>
          Save
        </Button>
      </form>
    </Section>
  );
}

function NotificationsSection() {
  const toast = useToast();
  const settings = useNotificationSettings();
  const update = useUpdateNotificationSettings();
  const [permission, setPermission] = useState<PushPermission>(() => pushPermission());
  const [enabling, setEnabling] = useState(false);

  const enable = async () => {
    setEnabling(true);
    try {
      const p = await enablePush();
      setPermission(p);
      if (p === 'granted') toast.show({ message: 'Push notifications are on for this browser', tone: 'success' });
      void settings.refetch();
    } catch (e) {
      toast.show({ message: errorMessage(e), tone: 'error' });
    } finally {
      setEnabling(false);
    }
  };

  return (
    <Section id="notifications-h" title="Notifications" description="Choose what HOMI tells you about. Everything also shows in the notification list.">
      {permission === 'denied' ? (
        <Banner tone="attention" icon={BellOff}>
          Push notifications are blocked in your browser. You'll still see them in HOMI. To get push alerts, allow notifications in your browser's site settings.
        </Banner>
      ) : permission === 'unsupported' || !pushSupported() ? null : permission !== 'granted' || !settings.data?.pushPermissionRegistered ? (
        <div className={styles.pushRow}>
          <span className="t-small">Get alerts on this device even when HOMI is closed.</span>
          <Button variant="secondary" size="sm" loading={enabling} onClick={() => void enable()} write>
            Turn on push
          </Button>
        </div>
      ) : null}
      {settings.isPending ? (
        <SkeletonRows count={4} leading={false} />
      ) : settings.error ? (
        <InlineError message="Couldn't load notification settings." onRetry={() => void settings.refetch()} />
      ) : (
        <div className={styles.toggles}>
          {settings.data.types.map((t) => (
            <Toggle
              key={t.type}
              label={NOTIFICATION_TYPE_LABELS[t.type as NotificationType]}
              checked={t.enabled}
              onChange={(enabled) =>
                update.mutate(
                  settings.data.types.map((x) => (x.type === t.type ? { ...x, enabled } : x)),
                  { onSuccess: () => toast.show({ message: 'Saved', tone: 'success' }), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) },
                )
              }
            />
          ))}
        </div>
      )}
    </Section>
  );
}

function AlexaSection() {
  return (
    <Section id="alexa-h" title="Alexa" description="Add reminders and shopping, and hear today's tasks, by voice.">
      <AlexaControls />
    </Section>
  );
}

function StaplesSection() {
  const toast = useToast();
  const staples = useStaples();
  const update = useUpdateStaples();
  const [pickerKey, setPickerKey] = useState(0);
  const ids = (staples.data ?? []).map((s) => s.id);
  const save = (next: string[]) => update.mutate(next, { onSuccess: () => toast.show({ message: 'Saved', tone: 'success' }), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) });
  return (
    <Section id="staples-h" title="Pantry staples" description="Staples are assumed to be in stock, so recipes never count them as missing.">
      {staples.isPending ? (
        <SkeletonRows count={1} leading={false} />
      ) : staples.error ? (
        <InlineError message="Couldn't load staples." onRetry={() => void staples.refetch()} />
      ) : (
        <>
          {/* An empty list role is invalid (ARIA required children), so the empty text replaces the list. */}
          {staples.data.length ? (
            <div className={styles.chips} aria-label="Staples" role="list">
              {staples.data.map((s) => (
                <span role="listitem" key={s.id}>
                  <InputChip label={s.name} onRemove={() => save(ids.filter((id) => id !== s.id))} />
                </span>
              ))}
            </div>
          ) : (
            <p className="t-small t-secondary">No staples yet.</p>
          )}
          <IngredientPicker
            key={pickerKey}
            label="Add a staple"
            placeholder="e.g. Salt"
            allowCreate={false}
            clearOnPick
            onPick={(ing) => {
              setPickerKey((k) => k + 1);
              if (!ids.includes(ing.id)) save([...ids, ing.id]);
            }}
          />
        </>
      )}
    </Section>
  );
}

function RulesSection() {
  const toast = useToast();
  const rules = useRules(true);
  const update = useUpdateRules();
  return (
    <Section id="rules-h" title="Automation rules" description="What HOMI does for you when things happen. Turn off anything you'd rather do yourself.">
      {rules.isPending ? (
        <SkeletonRows count={5} leading={false} />
      ) : rules.error ? (
        <InlineError message="Couldn't load rules." onRetry={() => void rules.refetch()} />
      ) : (
        <div className={styles.toggles}>
          {rules.data.map((r) => (
            <Toggle
              key={r.ruleId}
              label={r.name}
              description={r.description}
              checked={r.enabled}
              onChange={(enabled) => update.mutate([{ ruleId: r.ruleId, enabled }], { onSuccess: () => toast.show({ message: 'Saved', tone: 'success' }), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) })}
            />
          ))}
        </div>
      )}
    </Section>
  );
}

