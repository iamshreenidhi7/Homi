import { useState } from 'react';
import { Button, ConfirmDialog, InlineError, SkeletonRows, useToast } from '@/design-system';
import { useMe } from '@/app/providers/AuthProvider';
import { errorMessage } from '@/lib/errors/messages';
import { formatFullDate, todayISO } from '@/lib/format';
import { useAlexaStatus, useUnlinkAlexa } from '../api/queries';
import styles from './voice.module.css';

/** The Alexa link in Settings (ADR 0035). Linking starts in the Alexa app, so here it can only be ended. */
export function AlexaControls() {
  const me = useMe();
  const toast = useToast();
  const status = useAlexaStatus();
  const unlink = useUnlinkAlexa();
  const [confirming, setConfirming] = useState(false);

  if (status.isPending) return <SkeletonRows count={1} leading={false} />;
  if (status.error) return <InlineError message="Couldn't load your Alexa link." onRetry={() => void status.refetch()} />;
  if (!status.data.linked)
    return (
      <p className={`t-body ${styles.text}`}>
        {status.data.available ? 'Not linked. Open the Alexa app, find the HOMI skill and choose Enable.' : "Alexa isn't available yet."}
      </p>
    );

  return (
    <div className={styles.row}>
      <span className="t-body">Linked{status.data.linkedAt ? ` since ${formatFullDate(todayISO(me.household?.timezone, new Date(status.data.linkedAt)))}` : ''}</span>
      <Button variant="secondary" onClick={() => setConfirming(true)}>
        Unlink
      </Button>
      <ConfirmDialog
        open={confirming}
        onOpenChange={setConfirming}
        title="Unlink Alexa?"
        description="Alexa won't be able to use your HOMI account. You can link it again in the Alexa app."
        confirmLabel="Unlink"
        onConfirm={() =>
          unlink.mutate(undefined, {
            onSuccess: () => {
              setConfirming(false);
              toast.show({ message: 'Alexa unlinked', tone: 'success' });
            },
            onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
          })
        }
      />
    </div>
  );
}
