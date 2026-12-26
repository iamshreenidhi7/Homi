import { lazy, Suspense, type ComponentType, type ReactNode } from 'react';
import { createBrowserRouter, Navigate, Outlet, ScrollRestoration } from 'react-router-dom';
import { PublicOnly, RequireAuth, RequireHousehold, RequireNoHousehold } from './guards/guards';
import { AppShell } from './shell/AppShell';
import { AppLoading } from './shell/AppLoading';
import { RouteErrorBoundary } from './shell/RouteErrorBoundary';
import { NotFoundRoute } from './shell/NotFoundRoute';

/** Route-level code splitting (ARCHITECTURE §5.2): each screen is its own chunk. */
function lazyPage<M extends Record<string, unknown>>(loader: () => Promise<M>, name: keyof M & string) {
  return lazy(async () => {
    const mod = await loader();
    return { default: mod[name] as ComponentType };
  });
}

const LandingPage = lazyPage(() => import('@/features/auth/pages/LandingPage'), 'LandingPage');
const SignupPage = lazyPage(() => import('@/features/auth/pages/SignupPage'), 'SignupPage');
const LoginPage = lazyPage(() => import('@/features/auth/pages/LoginPage'), 'LoginPage');
const ForgotPasswordPage = lazyPage(() => import('@/features/auth/pages/ForgotPasswordPage'), 'ForgotPasswordPage');
const ResetPasswordPage = lazyPage(() => import('@/features/auth/pages/ResetPasswordPage'), 'ResetPasswordPage');
const HouseholdSetupPage = lazyPage(() => import('@/features/onboarding/pages/HouseholdSetupPage'), 'HouseholdSetupPage');
const QuickStartPage = lazyPage(() => import('@/features/onboarding/pages/QuickStartPage'), 'QuickStartPage');
const DashboardPage = lazyPage(() => import('@/features/dashboard/pages/DashboardPage'), 'DashboardPage');
const MyDayPage = lazyPage(() => import('@/features/tasks/pages/MyDayPage'), 'MyDayPage');
const TaskDetailPage = lazyPage(() => import('@/features/tasks/pages/TaskDetailPage'), 'TaskDetailPage');
const HomeCarePage = lazyPage(() => import('@/features/homecare/pages/HomeCarePage'), 'HomeCarePage');
const ChoreHistoryPage = lazyPage(() => import('@/features/homecare/pages/ChoreHistoryPage'), 'ChoreHistoryPage');
const PantryPage = lazyPage(() => import('@/features/pantry/pages/PantryPage'), 'PantryPage');
const RecipesPage = lazyPage(() => import('@/features/recipes/pages/RecipesPage'), 'RecipesPage');
const RecipeDetailPage = lazyPage(() => import('@/features/recipes/pages/RecipeDetailPage'), 'RecipeDetailPage');
const RecipeFormPage = lazyPage(() => import('@/features/recipes/pages/RecipeFormPage'), 'RecipeFormPage');
const FindRecipePage = lazyPage(() => import('@/features/recipes/pages/FindRecipePage'), 'FindRecipePage');
const MealPlanPage = lazyPage(() => import('@/features/recipes/pages/MealPlanPage'), 'MealPlanPage');
const ShoppingPage = lazyPage(() => import('@/features/shopping/pages/ShoppingPage'), 'ShoppingPage');
const WardrobePage = lazyPage(() => import('@/features/wardrobe/pages/WardrobePage'), 'WardrobePage');
const OutfitsPage = lazyPage(() => import('@/features/wardrobe/pages/OutfitsPage'), 'OutfitsPage');
const SavedOutfitsPage = lazyPage(() => import('@/features/wardrobe/pages/SavedOutfitsPage'), 'SavedOutfitsPage');
const TripsPage = lazyPage(() => import('@/features/wardrobe/pages/TripsPage'), 'TripsPage');
const TripPage = lazyPage(() => import('@/features/wardrobe/pages/TripPage'), 'TripPage');
const DevicesPage = lazyPage(() => import('@/features/devices/pages/DevicesPage'), 'DevicesPage');
const DeviceDetailPage = lazyPage(() => import('@/features/devices/pages/DeviceDetailPage'), 'DeviceDetailPage');
const NotificationsPage = lazyPage(() => import('@/features/notifications/pages/NotificationsPage'), 'NotificationsPage');
const HouseholdPage = lazyPage(() => import('@/features/household/pages/HouseholdPage'), 'HouseholdPage');
const SettingsPage = lazyPage(() => import('@/features/settings/pages/SettingsPage'), 'SettingsPage');
const LinkAlexaPage = lazyPage(() => import('@/features/voice/pages/LinkAlexaPage'), 'LinkAlexaPage');
const MorePage = lazyPage(() => import('./shell/MorePage'), 'MorePage');

function Root() {
  return (
    <>
      <ScrollRestoration />
      <Outlet />
    </>
  );
}

function Standalone({ children }: { children: ReactNode }) {
  return (
    <RouteErrorBoundary>
      <Suspense fallback={<AppLoading />}>{children}</Suspense>
    </RouteErrorBoundary>
  );
}

export const router = createBrowserRouter([
  {
    element: <Root />,
    children: [
      { path: '/', element: <PublicOnly><Standalone><LandingPage /></Standalone></PublicOnly> },
      { path: '/signup', element: <PublicOnly><Standalone><SignupPage /></Standalone></PublicOnly> },
      { path: '/login', element: <PublicOnly><Standalone><LoginPage /></Standalone></PublicOnly> },
      // Open to everyone: a reset link must also work in a browser that is still signed in.
      { path: '/forgot-password', element: <Standalone><ForgotPasswordPage /></Standalone> },
      { path: '/reset-password', element: <Standalone><ResetPasswordPage /></Standalone> },
      // Opened by the Alexa app for account linking (ADR 0035); login returns here.
      { path: '/link-alexa', element: <RequireAuth><RequireHousehold><Standalone><LinkAlexaPage /></Standalone></RequireHousehold></RequireAuth> },
      {
        path: '/onboarding/household',
        element: (
          <RequireAuth>
            <RequireNoHousehold>
              <Standalone>
                <HouseholdSetupPage />
              </Standalone>
            </RequireNoHousehold>
          </RequireAuth>
        ),
      },
      {
        path: '/onboarding/start',
        element: (
          <RequireAuth>
            <RequireHousehold>
              <Standalone>
                <QuickStartPage />
              </Standalone>
            </RequireHousehold>
          </RequireAuth>
        ),
      },
      {
        element: (
          <RequireAuth>
            <RequireHousehold>
              <AppShell />
            </RequireHousehold>
          </RequireAuth>
        ),
        children: [
          { path: '/home', element: <DashboardPage /> },
          { path: '/day', element: <MyDayPage /> },
          { path: '/day/task/:id', element: <TaskDetailPage /> },
          { path: '/homecare', element: <HomeCarePage /> },
          { path: '/homecare/history', element: <ChoreHistoryPage /> },
          {
            path: '/kitchen',
            element: <Outlet />,
            children: [
              { index: true, element: <Navigate to="/kitchen/pantry" replace /> },
              { path: 'pantry', element: <PantryPage /> },
              { path: 'recipes', element: <RecipesPage /> },
              { path: 'meals', element: <MealPlanPage /> },
              { path: 'shopping', element: <ShoppingPage /> },
            ],
          },
          { path: '/kitchen/recipes/new', element: <RecipeFormPage /> },
          { path: '/kitchen/recipes/find', element: <FindRecipePage /> },
          { path: '/kitchen/recipes/:id', element: <RecipeDetailPage /> },
          { path: '/kitchen/recipes/:id/edit', element: <RecipeFormPage /> },
          { path: '/wardrobe', element: <WardrobePage /> },
          { path: '/wardrobe/outfits', element: <OutfitsPage /> },
          { path: '/wardrobe/travel', element: <TripsPage /> },
          { path: '/wardrobe/travel/:id', element: <TripPage /> },
          { path: '/wardrobe/saved', element: <SavedOutfitsPage /> },
          { path: '/devices', element: <DevicesPage /> },
          { path: '/devices/:id', element: <DeviceDetailPage /> },
          { path: '/notifications', element: <NotificationsPage /> },
          { path: '/household', element: <HouseholdPage /> },
          { path: '/settings', element: <SettingsPage /> },
          { path: '/more', element: <MorePage /> },
        ],
      },
      { path: '*', element: <NotFoundRoute /> },
    ],
  },
]);
