// Copyright (c) Microsoft Corporation. All rights reserved.
// Licensed under the MIT license.

package pers.roinflam.kuvalich.mc112.command.brigadier;

import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;

@FunctionalInterface
public interface ResultConsumer<S> {
    void onCommandComplete(CommandContext<S> context, boolean success, int result);
}
