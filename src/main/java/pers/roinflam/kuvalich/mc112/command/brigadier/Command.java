// Copyright (c) Microsoft Corporation. All rights reserved.
// Licensed under the MIT license.

package pers.roinflam.kuvalich.mc112.command.brigadier;

import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;

@FunctionalInterface
public interface Command<S> {
    int SINGLE_SUCCESS = 1;

    int run(CommandContext<S> context) throws CommandSyntaxException;
}
