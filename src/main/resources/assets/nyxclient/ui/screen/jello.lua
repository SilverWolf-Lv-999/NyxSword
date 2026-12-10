local screen = {}

local WHITE = 0xFFF9F9FA
local HEADER = 0xFFEDEDEF
local BORDER = 0xFFD8D9DD
local TEXT = 0xFF26282E
local TEXT_MUTED = 0xFF777B84
local TEXT_SUBTLE = 0xFFA4A7AE
local ACTIVE = 0xFF0FAFE9








local MODULE_HEADER = 30
local MODULE_ROW = 15

local volume_popup = 0

local function clamp(value, minimum, maximum)
    return math.max(minimum, math.min(maximum, value))
end

local function ease_out_cubic(value)
    local inverse = 1 - clamp(value, 0, 1)
    return 1 - inverse * inverse * inverse
end

local function ease_out_back(value)
    local c1 = 1.70158
    local c3 = c1 + 1
    local shifted = clamp(value, 0, 1) - 1
    return 1 + c3 * shifted * shifted * shifted + c1 * shifted * shifted
end

local function animate_exp(current, target, speed, frame_seconds)
    return target + (current - target) * math.exp(-speed * (frame_seconds or 1 / 60))
end

local function border(x, y, width, height, color)
    ui.rect(x, y, width, 1, color)
    ui.rect(x, y + height - 1, width, 1, color)
    ui.rect(x, y, 1, height, color)
    ui.rect(x + width - 1, y, 1, height, color)
end

local function card_motion(state, index)
    local age = math.max(0, (state.open_age or 0) - (index - 1) * 0.020)
    local progress = ease_out_back(clamp(age / 0.18, 0, 1))
    return clamp(age / 0.11, 0, 1), 0.78 + 0.22 * progress
end

local function render_background(state)
    -- The original Jello screen uses one continuous, strongly softened world image.
    ui.panel(0, 0, state.width, state.height, 0, 24, 0x36FFFFFF, 0x42070A10, 0, 0)
end

local function module_grid(state)
    local half = state.width * 0.5
    local width = clamp(state.width * 0.1035, 86, 112)
    local height = clamp(state.height * 0.297, 142, 194)
    local gap_x = clamp(state.width * 0.0095, 8, 12)
    local gap_y = clamp(state.height * 0.0195, 9, 14)
    local grid_width = width * 3 + gap_x * 2
    local grid_height = height * 2 + gap_y
    local left = (half - grid_width) * 0.5
    local top = (state.height - grid_height) * 0.5
    return left, top, width, height, gap_x, gap_y
end

local function render_module_card(state, category, index, x, y, width, height)
    local alpha, scale = card_motion(state, index)
    if alpha <= 0.001 then
        return
    end
    local content_y = y + MODULE_HEADER
    local content_h = math.max(1, height - MODULE_HEADER)
    local content_height = #(category.modules or {}) * MODULE_ROW
    local interactive = state.interactive and not state.modal_blocking

    ui.scale(scale, scale, x + width * 0.5, y + height * 0.5, function()
        ui.rect(x, y, width, height, ui.opacity(WHITE, alpha))
        ui.rect(x, y, width, MODULE_HEADER, ui.opacity(HEADER, alpha))
        border(x, y, width, height, ui.opacity(BORDER, alpha * 0.55))
        ui.text_font(ui.trim_text("text", category.label or "", 12, width - 20),
            x + 10, y + 8, 12, ui.opacity(TEXT_MUTED, alpha))

        local scroll = ui.scroll("jello:category:" .. (category.id or tostring(index)),
            x, content_y, width, content_h, content_height, MODULE_ROW * 1.5)
        ui.clip(x, content_y, width, content_h, function()
            for row_index, module in ipairs(category.modules or {}) do
                local row_y = content_y + (row_index - 1) * MODULE_ROW - scroll
                if row_y + MODULE_ROW > content_y and row_y < content_y + content_h then
                    local enabled = clamp(module.enabled_progress or 0, 0, 1)
                    local hovered = interactive and ui.hovered(x, row_y, width, MODULE_ROW)
                    if enabled > 0.001 then
                        ui.rect(x, row_y, width, MODULE_ROW, ui.opacity(ACTIVE, alpha * enabled))
                    elseif hovered then
                        ui.rect(x, row_y, width, MODULE_ROW, ui.opacity(0x10000000, alpha))
                    end
                    ui.text_font(ui.trim_text("text", module.name or "", 9, width - 18),
                        x + 10 + enabled * 4, row_y + 3, 9,
                        ui.opacity(ui.mix(TEXT, 0xFFFFFFFF, enabled), alpha))
                    ui.custom("module_bounds", module.index, x, row_y, width, MODULE_ROW,
                        content_y, interactive, content_h)
                end
            end
        end)

        local maximum = math.max(0, content_height - content_h)
        if maximum > 0 then
            local bar_h = clamp(content_h * content_h / content_height, 12, content_h)
            local bar_y = content_y + (content_h - bar_h) * (scroll / maximum)
            ui.rect(x + width - 1, bar_y, 1, bar_h, ui.opacity(0x60000000, alpha))
        end
    end)
end

local function render_modal(state)
    local progress = clamp(state.modal_progress or 0, 0, 1)
    local modal = state.modal or {}
    if progress <= 0.004 or not modal.module_index then
        return
    end
    local alpha = (state.screen_visibility or 1) * clamp(progress * 1.5, 0, 1)
    local width = clamp(state.width * 0.48, 310, 520)
    local height = clamp(state.height * 0.70, 230, 430)
    width = math.min(width, state.width - 34)
    height = math.min(height, state.height - 34)
    local x = (state.width - width) * 0.5
    local y = (state.height - height) * 0.5
    local header_h = 61

    ui.rect(0, 0, state.width, state.height, ui.opacity(0x99000000, alpha))
    ui.hitbox(0, 0, state.width, state.height, "block", nil, true)
    ui.scale(state.modal_scale or 1, state.modal_scale or 1,
        x + width * 0.5, y + height * 0.5, function()
            ui.rect(x, y, width, height, ui.opacity(WHITE, alpha))
            ui.rect(x, y, width, header_h, ui.opacity(HEADER, alpha))
            border(x, y, width, height, ui.opacity(BORDER, alpha))
            ui.text_centered(ui.trim_text("display", modal.name or "Module", 16, width - 70),
                x + width * 0.5, y + 12, 16, ui.opacity(TEXT, alpha))
            ui.text_centered(ui.trim_text("text", modal.description or "", 8, width - 60),
                x + width * 0.5, y + 35, 8, ui.opacity(TEXT_MUTED, alpha))
            ui.text_font("X", x + width - 25, y + 18, 10, ui.opacity(TEXT_MUTED, alpha))

            local content_y = y + header_h
            local content_h = height - header_h
            local content_w = width
            local scroll = ui.scroll("jello:modal", x, content_y, content_w, content_h,
                modal.content_height or 0, 34)
            ui.clip(x, content_y, content_w, content_h, function()
                if #(modal.values or {}) == 0 then
                    ui.text_centered("该模块没有配置项", x + width * 0.5,
                        content_y + content_h * 0.5 - 5, 10, ui.opacity(TEXT_SUBTLE, alpha))
                    return
                end
                local value_y = content_y - scroll
                for _, value in ipairs(modal.values or {}) do
                    if value_y + value.height > content_y and value_y < content_y + content_h then
                        ui.custom("setting", modal.module_index, value.index, x, value_y,
                            content_w, value.height, content_y, content_h,
                            state.modal_target_open and progress > 0.88)
                        ui.rect(x + 14, value_y + value.height - 1, content_w - 28, 1,
                            ui.opacity(0xFFE4E5E8, alpha))
                    end
                    value_y = value_y + value.height + 1
                end
            end)
        end)
    ui.hitbox(x + width - 38, y, 38, header_h,
        "modal_close", nil, state.modal_target_open and progress > 0.88)
end

function screen.init(state)
    volume_popup = 0
end

function screen.render(state)
    local visibility = state.screen_visibility or 1
    if visibility <= 0.001 then
        return
    end
    render_background(state)
    ui.scale(state.screen_scale or 1, state.screen_scale or 1,
        state.width * 0.5, state.height * 0.5, function()
            local left, top, card_w, card_h, gap_x, gap_y = module_grid(state)
            for index, category in ipairs(state.categories or {}) do
                local column = (index - 1) % 3
                local row = math.floor((index - 1) / 3)
                render_module_card(state, category, index,
                    left + column * (card_w + gap_x),
                    top + row * (card_h + gap_y),
                    card_w, card_h)
            end

            render_modal(state)
        end)
end

function screen.key_pressed(state, key)
    return false
end

return screen
