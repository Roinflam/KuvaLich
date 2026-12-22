local base = require("tacz_default_state_machine")
local ready = setmetatable({}, {__index = base.main_track_states.idle})

local function main(ctx)
    return ctx:getTrack(base.STATIC_TRACK_LINE, base.MAIN_TRACK)
end

local review = setmetatable({}, {__index = base.main_track_states.inspect})

local function inspect(self, ctx)
    local empty = not ctx:hasBulletInBarrel() and ctx:getAmmoCount() <= 0
    local name = empty and "inspect_empty" or "inspect"
    self.nextReview = self.nextReview or {}
    local alternate = self.nextReview[name]
    self.nextReview[name] = not alternate
    ctx:runAnimation(alternate and name .. "_alt" or name, main(ctx), false, PLAY_ONCE_STOP, 0.12)
    return self.main_track_states.inspect
end

function review.transition(self, ctx, input)
    if input == self.INPUT_INSPECT_RETREAT then return self.main_track_states.idle end
    if input == INPUT_INSPECT then return end
    if input == INPUT_PUT_AWAY or input == INPUT_RELOAD or input == INPUT_FIRE_SELECT then
        local nextState = self.main_track_states.idle.transition(self, ctx, input)
        self.keepMain = nextState ~= nil
        return nextState
    end
    if input == INPUT_SHOOT or ctx:getAimingProgress() > 0 then
        ctx:runAnimation("inspect_back", main(ctx), false, PLAY_ONCE_STOP, 0.11)
        self.keepMain = true
        return self.main_track_states.idle
    end
    return base.main_track_states.inspect.transition(self, ctx, input)
end

function review.exit(self, ctx)
    -- A replacement clip has already started on the main track.
    if self.keepMain then
        self.keepMain = nil
        ctx:setShouldHideCrossHair(false)
    else
        base.main_track_states.inspect.exit(self, ctx)
    end
end

function ready.transition(self, ctx, input)
    if input == INPUT_INSPECT and ctx:getAimingProgress() < 1 then
        return inspect(self, ctx)
    end
    return base.main_track_states.idle.transition(self, ctx, input)
end

local tracks = setmetatable({idle = ready, inspect = review}, {__index = base.main_track_states})
local volley = {}
function volley.transition(self, ctx, input)
    if input == "kuva_left" or input == "kuva_right" then
        self.nextSide = input
    elseif input == INPUT_SHOOT then
        self.left = self.nextSide == "kuva_left" or (not self.nextSide and not self.left)
        self.nextSide = nil
        ctx:runAnimation(self.left and "shoot_pair" or "shoot", ctx:findIdleTrack(base.GUN_KICK_TRACK_LINE, false),
            true, PLAY_ONCE_STOP, 0)
    end
end

local machine = setmetatable({main_track_states = tracks, gun_kick_state = volley}, {__index = base})

function machine:initialize(ctx)
    self.nextReview, self.keepMain = nil, nil
    self.nextSide, self.left = nil, false
    base.initialize(self, ctx)
end

return require("kuvalich_kuva_spin_states").attach(machine)
