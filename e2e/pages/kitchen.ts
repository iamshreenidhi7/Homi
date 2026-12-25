import { expect, type Locator } from '@playwright/test';
import { Screen } from './base';

/** S16 Recipes (What's Cooking?). */
export class RecipesPage extends Screen {
  async open(): Promise<this> {
    await this.page.goto('/kitchen/recipes');
    await expect(this.page.getByRole('searchbox', { name: 'Search recipes' }).or(this.page.getByRole('textbox', { name: 'Search recipes' }))).toBeVisible();
    return this;
  }

  async meal(name: 'All' | 'Breakfast' | 'Lunch' | 'Dinner' | 'Snack'): Promise<void> {
    await this.page.getByRole('radio', { name }).click();
  }

  async search(text: string): Promise<void> {
    await this.page.getByRole('searchbox', { name: 'Search recipes' }).or(this.page.getByRole('textbox', { name: 'Search recipes' })).fill(text);
  }

  /** A recipe card link: "Jeera Rice, 85% match". */
  card(name: string): Locator {
    return this.page.getByRole('link', { name: new RegExp(`^${escape(name)}, \\d+% match`) });
  }
}

/** S17 Recipe detail with the S18 Cook this sheet. */
export class RecipeDetailPage extends Screen {
  /** Plans the meal for today or tomorrow at a time (HH:mm). */
  async cookThis(recipe: string, day: 'Today' | 'Tomorrow', time: string): Promise<void> {
    await this.visibleButton('Cook this').click();
    await expect(this.dialog.getByRole('heading', { name: `Cook ${recipe}` })).toBeVisible();
    await this.dialog.getByRole('button', { name: day, exact: true }).click();
    await this.dialog.getByLabel('Time').fill(time);
    await this.dialog.getByRole('button', { name: 'Plan meal' }).click();
    await expect(this.dialog).toBeHidden();
  }
}

/** S21 Custom recipe form, for a new recipe or an existing one. */
export class RecipeFormPage extends Screen {
  get name(): Locator {
    return this.page.getByLabel('Recipe name');
  }

  get description(): Locator {
    return this.page.getByLabel('Short description');
  }

  async openNew(): Promise<this> {
    await this.page.goto('/kitchen/recipes/new');
    await expect(this.heading('New recipe')).toBeVisible();
    return this;
  }

  async openEdit(id: string): Promise<this> {
    await this.page.goto(`/kitchen/recipes/${id}/edit`);
    await expect(this.name).not.toHaveValue('');
    return this;
  }

  async fillBasics(basics: { name: string; description: string }): Promise<void> {
    await this.name.fill(basics.name);
    await this.description.fill(basics.description);
  }

  /** Picks a catalogue ingredient for a row (1-based) and sets its amount in the ingredient's own unit. */
  async ingredient(row: number, name: string, amount: string): Promise<void> {
    const item = this.page.getByRole('region', { name: /^Ingredients/ }).getByRole('listitem').filter({ hasText: `Ingredient ${row}` });
    await item.getByRole('combobox', { name: `Ingredient ${row}` }).fill(name);
    await this.page.getByRole('option', { name: new RegExp(`^${escape(name)}`, 'i') }).first().click();
    await item.getByLabel('Quantity', { exact: true }).fill(amount);
  }

  async step(row: number, text: string): Promise<void> {
    const field = this.page.getByRole('textbox', { name: `Step ${row}` });
    await field.fill(text);
    // Room to read the step while typing it, on phones too.
    expect((await field.boundingBox())?.width).toBeGreaterThan(200);
  }

  async choosePhoto(file: string): Promise<void> {
    const chooser = this.page.waitForEvent('filechooser');
    await this.page.getByRole('button', { name: /^(Choose a file|Choose from gallery|Replace photo)$/ }).click();
    await (await chooser).setFiles(file);
    await expect(this.page.getByRole('img', { name: 'Selected recipe photo' })).toBeVisible();
  }

  async save(button: 'Add recipe' | 'Save recipe'): Promise<void> {
    await this.page.getByRole('button', { name: button, exact: true }).click();
  }
}

/** S22 Shopping list with the S23 restock sheet. */
export class ShoppingPage extends Screen {
  async open(): Promise<this> {
    await this.page.goto('/kitchen/shopping');
    await expect(this.page.getByRole('combobox', { name: 'Add an item' }).or(this.page.getByLabel('Add an item'))).toBeVisible();
    return this;
  }

  /** The bought checkbox of an item; its name starts with the item name ("Bay leaf, 1 g"). */
  item(name: string): Locator {
    return this.page.getByRole('checkbox', { name: new RegExp(`^${escape(name)}(,|$)`, 'i') });
  }

  /** A category or "In basket" section. */
  section(title: string): Locator {
    return this.page.getByRole('region', { name: new RegExp(`^${escape(title)}`) });
  }

  async addCustom(text: string): Promise<void> {
    const field = this.page.getByRole('combobox', { name: 'Add an item' }).or(this.page.getByLabel('Add an item')).first();
    await field.fill(text);
    await field.press('Enter');
    await expect(this.item(text)).toBeVisible();
  }

  async tick(name: string): Promise<void> {
    await this.item(name).click();
    await expect(this.item(name)).toBeChecked();
  }

  /**
   * Done shopping → the restock sheet; sets each item's amount, then adds them to the pantry. Hand-typed items named
   * in `handTyped` are switched on first; the others are only cleared from the list (ADR 0020).
   */
  async doneShopping(amounts: Record<string, string>, handTyped: string[] = []): Promise<void> {
    await this.visibleButton(/^Done shopping/).click();
    await expect(this.dialog.getByRole('heading', { name: 'Add to pantry' })).toBeVisible();
    for (const name of handTyped) await this.dialog.getByRole('switch', { name: `Add to pantry (${name})` }).click();
    for (const [name, amount] of Object.entries(amounts)) await this.dialog.getByLabel(`Quantity of ${name}`).fill(amount);
    await this.dialog.getByRole('button', { name: 'Add to pantry' }).click();
    await expect(this.dialog).toBeHidden();
  }
}

function escape(s: string): string {
  return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}
