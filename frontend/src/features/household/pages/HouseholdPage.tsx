import { useState } from 'react';
import { Copy, Crown, Pencil, RefreshCw, UserMinus } from 'lucide-react';
import type { HouseholdMember } from '@/api/contract';
import {
  Avatar,
  Badge,
  Button,
  Card,
  ConfirmDialog,
  ErrorState,
  ListContainer,
  ListRow,
  LoadingState,
  OverflowMenu,
  PageHeader,
  SectionHeading,
  SelectField,
  Sheet,
  SkeletonRows,
  TextField,
  useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { useMe } from '@/app/providers/AuthProvider';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { useDeleteHousehold, useHousehold, useLeaveHousehold, useRegenerateInvite, useRemoveMember, useTransferOwnership, useUpdateHousehold } from '../api/queries';
import styles from './HouseholdPage.module.css';

type Pending = { kind: 'remove' | 'owner'; member: HouseholdMember } | { kind: 'regenerate' | 'leave' | 'delete' } | null;

/** Every IANA zone the browser knows, plus the current one in case it doesn't. */
function timezoneOptions(current: string) {
  const zones = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf('timeZone') : [];
  return Array.from(new Set([current, ...zones]))
    .sort((a, b) => a.localeCompare(b))
    .map((z) => ({ value: z, label: z.replace(/_/g, ' ') }));
}

/** S31 Household (DESIGN §15.9). */
export function HouseholdPage() {
  const me = useMe();
  const toast = useToast();
  const household = useHousehold();
  const update = useUpdateHousehold();
  const regenerate = useRegenerateInvite();
  const remove = useRemoveMember();
  const transfer = useTransferOwnership();
  const leave = useLeaveHousehold();
  const del = useDeleteHousehold();
  const [pending, setPending] = useState<Pending>(null);
  const [typedName, setTypedName] = useState('');
  const [deleteError, setDeleteError] = useState<string>();
  const [timezone, setTimezone] = useState('');
  const [renaming, setRenaming] = useState(false);
  const [newName, setNewName] = useState('');
  const [nameError, setNameError] = useState<string>();
  const isOwner = me.role === 'OWNER';

  if (household.isPending)
    return (
      <div className={page.container}>
        <PageHeader title="Household" />
        <LoadingState>
          <SkeletonRows count={5} />
        </LoadingState>
      </div>
    );
  if (household.error)
    return (
      <div className={page.container}>
        <PageHeader title="Household" />
        <ErrorState title="Couldn't load your household" reason={errorMessage(household.error)} onRetry={() => void household.refetch()} />
      </div>
    );

  const h = household.data;
  const alone = h.members.length === 1;
  const fail = (e: unknown) => toast.show({ message: errorMessage(e), tone: 'error' });
  const close = () => {
    setPending(null);
    setTypedName('');
    setDeleteError(undefined);
  };

  const copyCode = async () => {
    if (!h.inviteCode) return;
    try {
      await navigator.clipboard.writeText(h.inviteCode);
      toast.show({ message: 'Invite code copied', tone: 'success' });
    } catch {
      toast.show({ message: "Couldn't copy. Select the code and copy it yourself.", tone: 'error' });
    }
  };

  const saveName = () => {
    const name = newName.trim();
    if (!name) return setNameError('Enter a household name');
    if (name.length > 60) return setNameError('Keep the name under 60 characters');
    update.mutate(
      { name, timezone, version: h.version },
      {
        onSuccess: () => {
          toast.show({ message: 'Household saved', tone: 'success' });
          setRenaming(false);
        },
        onError: fail,
      },
    );
  };

  return (
    <div className={page.container}>
      <PageHeader
        title={h.name}
        documentTitle="Household"
        actions={
          isOwner ? (
            <Button
              variant="ghost"
              icon={Pencil}
              onClick={() => {
                setNewName(h.name);
                setTimezone(h.timezone);
                setNameError(undefined);
                setRenaming(true);
              }}
            >
              Edit
            </Button>
          ) : null
        }
      />

      {isOwner && h.inviteCode ? (
        <Card as="section" aria-labelledby="invite-h" className={styles.invite}>
          <h2 id="invite-h" className="t-h3" style={{ margin: 0 }}>
            {alone ? "It's just you for now." : 'Invite people'}
          </h2>
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            {alone ? 'Invite your family or flatmates. ' : ''}Share this code. Anyone with it can join {h.name}.
          </p>
          <p className={styles.code} aria-label={`Invite code ${h.inviteCode.split('').join(' ')}`}>
            {h.inviteCode}
          </p>
          <div className={styles.actions}>
            <Button variant={alone ? 'primary' : 'secondary'} icon={Copy} onClick={() => void copyCode()}>
              {alone ? 'Copy invite code' : 'Copy code'}
            </Button>
            <Button variant="ghost" icon={RefreshCw} onClick={() => setPending({ kind: 'regenerate' })}>
              Regenerate
            </Button>
          </div>
        </Card>
      ) : null}

      <section className={styles.section} aria-labelledby="members-h">
        <SectionHeading id="members-h" title="Members" count={h.members.length} first />
        <ListContainer>
          {h.members.map((m) => (
            <ListRow
              key={m.userId}
              leading={<Avatar name={m.name} colourIndex={m.colourIndex} size={40} decorative />}
              title={m.isCurrentUser ? `${m.name} (you)` : m.name}
              meta={[<Badge key="r" tone={m.role === 'OWNER' ? 'info' : 'neutral'}>{m.role === 'OWNER' ? 'Owner' : 'Member'}</Badge>]}
              trailing={
                isOwner && !m.isCurrentUser ? (
                  <OverflowMenu
                    label={`Options for ${m.name}`}
                    items={[
                      { label: 'Make owner', icon: Crown, onSelect: () => setPending({ kind: 'owner', member: m }) },
                      { label: 'Remove from household', icon: UserMinus, danger: true, onSelect: () => setPending({ kind: 'remove', member: m }) },
                    ]}
                  />
                ) : null
              }
            />
          ))}
        </ListContainer>
      </section>

      <div className={styles.section}>
        {isOwner ? (
          <Button variant="dangerGhost" onClick={() => setPending({ kind: 'delete' })}>
            Delete household
          </Button>
        ) : (
          <Button variant="dangerGhost" onClick={() => setPending({ kind: 'leave' })}>
            Leave household
          </Button>
        )}
      </div>

      <Sheet
        open={renaming}
        onOpenChange={setRenaming}
        title="Edit household"
        dirty={newName !== h.name || timezone !== h.timezone}
        onSubmit={(e) => {
          e.preventDefault();
          saveName();
        }}
        footer={
          <Button type="submit" variant="primary" fullWidth loading={update.isPending}>
            Save changes
          </Button>
        }
      >
        <TextField
          label="Household name"
          maxLength={60}
          value={newName}
          onChange={(e) => {
            setNewName(e.target.value);
            setNameError(undefined);
          }}
          error={nameError}
        />
        <div style={{ marginTop: 'var(--space-4)' }}>
          <SelectField
            label="Time zone"
            value={timezone}
            onChange={(e) => setTimezone(e.target.value)}
            options={timezoneOptions(h.timezone)}
            helper="Due times, reminders and the morning briefing follow it."
          />
        </div>
      </Sheet>

      <ConfirmDialog
        open={pending?.kind === 'regenerate'}
        onOpenChange={(o) => !o && close()}
        title="Regenerate the invite code?"
        description="The old code stops working. People already in the household stay."
        confirmLabel="Regenerate"
        loading={regenerate.isPending}
        onConfirm={() =>
          regenerate.mutate(undefined, {
            onSuccess: () => {
              toast.show({ message: 'New invite code ready', tone: 'success' });
              close();
            },
            onError: fail,
          })
        }
      />
      <ConfirmDialog
        open={pending?.kind === 'remove'}
        onOpenChange={(o) => !o && close()}
        title={pending?.kind === 'remove' ? `Remove ${pending.member.name}?` : ''}
        description="Their personal tasks and wardrobe are deleted. Shared chores they were assigned become unassigned."
        confirmLabel="Remove"
        tone="danger"
        loading={remove.isPending}
        onConfirm={() =>
          pending?.kind === 'remove' &&
          remove.mutate(pending.member.userId, {
            onSuccess: () => {
              toast.show({ message: `${pending.member.name} removed`, tone: 'success' });
              close();
            },
            onError: fail,
          })
        }
      />
      <ConfirmDialog
        open={pending?.kind === 'owner'}
        onOpenChange={(o) => !o && close()}
        title={pending?.kind === 'owner' ? `Make ${pending.member.name} the owner?` : ''}
        description="You become a member. Only the owner can manage members, rules and staples."
        confirmLabel="Make owner"
        loading={transfer.isPending}
        onConfirm={() =>
          pending?.kind === 'owner' &&
          transfer.mutate(pending.member.userId, {
            onSuccess: () => {
              toast.show({ message: `${pending.member.name} is now the owner`, tone: 'success' });
              close();
            },
            onError: fail,
          })
        }
      />
      <ConfirmDialog
        open={pending?.kind === 'leave'}
        onOpenChange={(o) => !o && close()}
        title={`Leave ${h.name}?`}
        description="Your personal tasks and wardrobe in this household are deleted. You can join again with a new invite code."
        confirmLabel="Leave household"
        tone="danger"
        loading={leave.isPending}
        onConfirm={() => leave.mutate(undefined, { onError: fail })}
      />
      <ConfirmDialog
        open={pending?.kind === 'delete'}
        onOpenChange={(o) => !o && close()}
        title={`Delete ${h.name}?`}
        description="Everything in it is deleted for every member: tasks, chores, pantry, recipes, wardrobe and devices. This can't be undone."
        confirmLabel="Delete household"
        tone="danger"
        loading={del.isPending}
        confirmDisabled={typedName !== h.name}
        onConfirm={() =>
          del.mutate(typedName, {
            onError: (e) => (isApiError(e) && e.code === 'CONFIRMATION_MISMATCH' ? setDeleteError("The name doesn't match.") : fail(e)),
          })
        }
      >
        <TextField
          label={`Type “${h.name}” to confirm`}
          autoComplete="off"
          value={typedName}
          onChange={(e) => {
            setTypedName(e.target.value);
            setDeleteError(undefined);
          }}
          error={deleteError}
        />
      </ConfirmDialog>
    </div>
  );
}
