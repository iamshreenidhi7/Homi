import { accountHandlers } from './account';
import { kitchenHandlers } from './kitchen';
import { miscHandlers } from './misc';
import { smartWardrobeHandlers } from './smartWardrobe';
import { taskHandlers } from './tasks';
import { voiceHandlers } from './voice';

export const handlers = [...accountHandlers, ...taskHandlers, ...kitchenHandlers, ...smartWardrobeHandlers, ...miscHandlers, ...voiceHandlers];
