import { Bookmark, Trash2 } from 'lucide-react';
import { EmptyState, ErrorState, LinkButton, LoadMore, LoadingState, OverflowMenu, SkeletonCards, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { errorMessage } from '@/lib/errors/messages';
import { formatRelativeDate } from '@/lib/format/dates';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useSavedOutfits, useUnsaveOutfit } from '../api/queries';
import { OutfitCard } from '../components/OutfitCard';
import { OutfitCarousel } from '../components/OutfitCarousel';
import { WardrobeHeader } from '../components/WardrobeHeader';

/** S27 Saved outfits with last-worn date; overflow menu to remove (DESIGN §15.6). */
export function SavedOutfitsPage() {
  const today = useToday();
  const toast = useToast();
  const saved = useSavedOutfits();
  const unsave = useUnsaveOutfit();
  return (
    <div className={page.container}>
      <WardrobeHeader documentTitle="Saved outfits" />
      {saved.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-4)' }}>
            <SkeletonCards count={3} imageRatio="4 / 1" />
          </div>
        </LoadingState>
      ) : !saved.data ? (
        <ErrorState title="Couldn't load saved outfits" reason={errorMessage(saved.error)} onRetry={() => void saved.refetch()} />
      ) : saved.data.items.length === 0 ? (
        <EmptyState
          icon={Bookmark}
          title="No saved outfits yet."
          description="Save an outfit idea you like to find it here again."
          action={
            <LinkButton variant="primary" to="/wardrobe/outfits">
              Get outfit ideas
            </LinkButton>
          }
        />
      ) : (
        <>
        <OutfitCarousel label="Saved outfits">
          {saved.data.items.map((o) => (
            <OutfitCard
              key={o.id}
              items={o.items}
              occasion={o.occasion}
              meta={<p className="t-caption t-secondary" style={{ margin: 'var(--space-1) 0 0' }}>{o.lastWornOn ? `Last worn ${formatRelativeDate(o.lastWornOn, today).toLowerCase()}` : 'Not worn yet'}</p>}
              actions={
                <OverflowMenu
                  label="Outfit options"
                  items={[
                    {
                      label: 'Remove from saved',
                      icon: Trash2,
                      danger: true,
                      write: true,
                      onSelect: () => unsave.mutate(o.id, { onSuccess: () => toast.show({ message: 'Removed from saved', tone: 'success' }), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) }),
                    },
                  ]}
                />
              }
            />
          ))}
        </OutfitCarousel>
        <LoadMore {...loadMoreProps(saved)} />
        </>
      )}
    </div>
  );
}
