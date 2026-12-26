local base = require("tacz_default_state_machine")
local beam = {}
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

local function track(ctx)
    return ctx:getTrack(base.BLENDING_TRACK_LINE, base.LOOP_TRACK)
end

local function clear(self, ctx)
    if self.phase then
        -- TaCZ stopAnimation leaves an in-flight transition target intact.
        -- Replace it outright before dropping the additive pose.
        local slot = track(ctx)
        ctx:runAnimation("beam_release", slot, true, PLAY_ONCE_STOP, 0)
        ctx:stopAnimation(slot)
    end
    self.phase, self.pulseAt, self.charge = nil, nil, 0
end

local function stage(self, ctx, name, style, blend)
    self.phase = name
    ctx:runAnimation(name, track(ctx), true, style, blend)
end

function beam.entry(self, ctx)
    clear(self, ctx)
end

function beam.exit(self, ctx)
    clear(self, ctx)
end

function beam.transition(self, ctx, input)
    if input == INPUT_SHOOT then
        local now = ctx:getCurrentTimestamp()
        local gap = self.pulseAt and now - self.pulseAt or 3000
        if gap < 0 then gap = 3000 end
        -- Mirror the existing visual warm-up using only the confirmed client pulses.
        if gap > 200 or self.phase == "beam_release" or not self.phase then
            self.charge = math.max(0, self.charge - math.max(0, gap - 800) / 2000)
            stage(self, ctx, "beam_open", PLAY_ONCE_HOLD, 0.045)
        else
            self.charge = math.min(1, self.charge + gap / 600)
            if self.charge >= 0.999 and self.phase ~= "beam_peak" then
                stage(self, ctx, "beam_peak", LOOP, 0.07)
            elseif self.phase == "beam_open" then
                stage(self, ctx, "beam_live", LOOP, 0.065)
            end
        end
        self.pulseAt = now
        ctx:runAnimation("shoot", ctx:findIdleTrack(base.GUN_KICK_TRACK_LINE, false),
            true, PLAY_ONCE_STOP, 0)
    elseif input == INPUT_RELOAD or input == INPUT_PUT_AWAY or input == INPUT_INSPECT or input == INPUT_DRAW then
        clear(self, ctx)
    end
end

function beam.update(self, ctx)
    if not self.phase then return end
    local delta = ctx:getCurrentTimestamp() - self.pulseAt
    if delta < 0 then
        clear(self, ctx)
    elseif self.phase == "beam_release" then
        if ctx:isStopped(track(ctx)) then self.phase = nil end
    elseif delta >= 200 then
        stage(self, ctx, "beam_release", PLAY_ONCE_STOP, 0.065)
    end
end

local tracks = setmetatable({idle = ready, inspect = review}, {__index = base.main_track_states})
local machine = setmetatable({main_track_states = tracks, gun_kick_state = beam,
    ADS_states = require("kuvalich_kuva_sight_states")}, {__index = base})

function machine:initialize(ctx)
    self.nextReview, self.keepMain = nil, nil
    base.initialize(self, ctx)
end

return machine
