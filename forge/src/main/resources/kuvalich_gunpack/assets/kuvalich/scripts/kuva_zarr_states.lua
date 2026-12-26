local base = require("tacz_default_state_machine")
local ready = setmetatable({}, {__index = base.main_track_states.idle})
local impulse = {}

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

local function finish(self, ctx)
    self.feedUntil = nil
    self.feedRequest = nil
    ctx:runAnimation("close", main(ctx), false, PLAY_ONCE_STOP, 0.14)
end

function ready.update(self, ctx)
    if not self.feedUntil and not self.feedRequest then return end
    local now = ctx:getCurrentTimestamp()
    local state = ctx:getReloadStateType()
    local feeding = state == EMPTY_RELOAD_FEEDING or state == TACTICAL_RELOAD_FEEDING
    if self.feedRequest then
        if not feeding then
            if now >= self.feedRequest or state ~= NOT_RELOADING then self.feedRequest = nil end
            return
        end
        self.feedRequest = nil
        local count = math.min(5, math.max(1, ctx:getMaxAmmoCount() - ctx:getAmmoCount()))
        self.feedTail = count == 5 and 400 or 0
        self.feedUntil = now + 1440 + (count - 1) * 840 + self.feedTail
        ctx:runAnimation("feed_" .. count, main(ctx), false, PLAY_ONCE_STOP, 0.12)
    elseif not feeding then
        if self.feedUntil - now > 500 + (self.feedTail or 0) then finish(self, ctx) end
        self.feedUntil = nil
    elseif ctx:isStopped(main(ctx)) then
        self.feedUntil = nil
        self.feedRequest = now + 250
    end
end

function ready.transition(self, ctx, input)
    if input == INPUT_PUT_AWAY or input == INPUT_INSPECT or input == INPUT_FIRE_SELECT or
       input == INPUT_SHOOT or input == INPUT_CANCEL_RELOAD then self.feedRequest = nil end
    if input == INPUT_INSPECT and ctx:getAimingProgress() < 1 then
        self.feedUntil = nil
        return inspect(self, ctx)
    elseif input == INPUT_RELOAD then
        -- Only a server-confirmed feed may move the hand to the next round.
        if not self.feedUntil then self.feedRequest = ctx:getCurrentTimestamp() + 1500 end
    elseif input == INPUT_CANCEL_RELOAD then
        if self.feedUntil and self.feedUntil - ctx:getCurrentTimestamp() > 390 then finish(self, ctx) end
    elseif input == INPUT_FIRE_SELECT then
        self.feedUntil = nil
        local name = ctx:getFireMode() == BURST and "fire_select_barrage" or "fire_select"
        ctx:runAnimation(name, main(ctx), false, PLAY_ONCE_STOP, 0.05)
    elseif input == INPUT_SHOOT then
        self.feedUntil = nil
        local slot = main(ctx)
        if not ctx:isStopped(slot) then
            -- Retire any pending blend as well as the current clip.
            ctx:runAnimation("close", slot, false, PLAY_ONCE_STOP, 0)
            ctx:stopAnimation(slot)
        end
    else
        if input == INPUT_PUT_AWAY or input == INPUT_INSPECT then self.feedUntil = nil end
        return base.main_track_states.idle.transition(self, ctx, input)
    end
    return self.main_track_states.idle
end

function impulse.transition(self, ctx, input)
    if input ~= INPUT_SHOOT then return end
    local name = ctx:getFireMode() == BURST and "shoot_barrage" or "shoot"
    ctx:runAnimation(name, ctx:findIdleTrack(base.GUN_KICK_TRACK_LINE, false), true, PLAY_ONCE_STOP, 0)
end

local tracks = setmetatable({idle = ready, inspect = review}, {__index = base.main_track_states})
local machine = setmetatable({main_track_states = tracks, gun_kick_state = impulse,
    ADS_states = require("kuvalich_kuva_sight_states")}, {__index = base})

function machine:initialize(ctx)
    self.nextReview, self.keepMain = nil, nil
    self.feedUntil = nil
    self.feedRequest = nil
    base.initialize(self, ctx)
end

return machine
