local base = require("tacz_default_state_machine")

-- 默认状态机是所有枪包共用的一张表，有的枪包会把里面的瞄准状态改成只认全自动，
-- 半自动枪开镜就不播 aim，遮光片一直合着。赤毒枪用自己这份。
local sight = {aiming_progress = 0, normal = {}, aiming = {}}

local function clear(ctx)
    return ctx:isStopped(ctx:getTrack(base.STATIC_TRACK_LINE, base.MAIN_TRACK))
end

local function ads(ctx)
    return ctx:getTrack(base.STATIC_TRACK_LINE, base.ADS_TRACK)
end

function sight.normal.update(self, ctx)
    local now = ctx:getAimingProgress()
    if (now > sight.aiming_progress or now == 1) and clear(ctx) then
        ctx:trigger(self.INPUT_AIM)
    else
        sight.aiming_progress = now
    end
end

sight.normal.entry = sight.normal.update

function sight.normal.transition(self, ctx, input)
    if input == self.INPUT_AIM then return sight.aiming end
end

function sight.aiming.entry(self, ctx)
    ctx:runAnimation("aim_start", ads(ctx), false, PLAY_ONCE_HOLD, 0.2)
    ctx:trigger(self.INPUT_INSPECT_RETREAT)
end

function sight.aiming.update(self, ctx)
    if ctx:isHolding(ads(ctx)) then
        ctx:runAnimation("aim", ads(ctx), false, PLAY_ONCE_HOLD, 0.2)
    end
    local now = ctx:getAimingProgress()
    if now < sight.aiming_progress or not clear(ctx) then
        ctx:trigger(self.INPUT_AIM_RETREAT)
    else
        sight.aiming_progress = now
    end
end

function sight.aiming.transition(self, ctx, input)
    if input == self.INPUT_AIM_RETREAT then
        ctx:runAnimation("aim_end", ads(ctx), false, PLAY_ONCE_STOP, 0.2)
        ctx:setAnimationProgress(ads(ctx), 1 - ctx:getAimingProgress(), true)
        return sight.normal
    end
end

return sight
