import { expect, type Locator } from '@playwright/test';
import { Screen } from './base';

/** S26 Outfit options. */
export class OutfitsPage extends Screen {
  async open(): Promise<this> {
    await this.page.goto('/wardrobe/outfits');
    await expect(this.page.getByRole('heading', { name: "What's the occasion?" })).toBeVisible();
    return this;
  }

  /** Types what the outfit is for, in the user's own words. */
  async ask(text: string): Promise<void> {
    await this.page.getByLabel('What are you dressing for?').fill(text);
    await this.page.getByRole('button', { name: 'Get outfits' }).click();
  }

  async occasion(name: string): Promise<void> {
    await this.page.getByRole('radio', { name }).click();
  }

  get ideas(): Locator {
    return this.page.getByRole('list', { name: 'Outfit ideas' }).locator('> li');
  }

  /** "Outfit: Blue kurta, Black jeans, White sneakers" on each idea. */
  outfitPicture(idea: Locator): Locator {
    return idea.getByRole('img', { name: /^Outfit: / });
  }
}
