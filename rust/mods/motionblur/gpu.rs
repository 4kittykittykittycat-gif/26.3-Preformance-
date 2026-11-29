// Motion Blur's pass (the renderer's side of `incari_motionblur`): the history drawn over the
// frame with a constant blend, out = mix(current, history, keep), then the frame copied into the
// history for the next. One full-screen triangle and one copy a frame while it's on; one atomic
// read while it's off. Render thread only: its state is a thread-local, never a lock.

use super::{HandDrawn, incari_motionblur as m};
use std::cell::RefCell;

const SHADER: &str = "
@group(0) @binding(0) var history: texture_2d<f32>;
@vertex fn vs(@builtin(vertex_index) i: u32) -> @builtin(position) vec4<f32> {
    return vec4<f32>(vec2<f32>(f32((i << 1u) & 2u), f32(i & 2u)) * 2.0 - 1.0, 0.0, 1.0);
}
@fragment fn fs(@builtin(position) p: vec4<f32>) -> @location(0) vec4<f32> {
    return textureLoad(history, vec2<i32>(p.xy), 0);
}
";

struct Blur {
    /// The format of the frame's view (the pipeline's target) and of its texture.
    format: wgpu::TextureFormat,
    texture_format: wgpu::TextureFormat,
    layout: wgpu::BindGroupLayout,
    pipeline: wgpu::RenderPipeline,
    history: Option<History>,
    last: Option<horizon_os::time::Instant>,
    run: m::Run,
}

/// The blurred frame before, at the frame's size.
struct History {
    size: [u32; 2],
    texture: wgpu::Texture,
    group: wgpu::BindGroup,
    valid: bool,
}

thread_local! {
    static BLUR: RefCell<Option<Blur>> = const { RefCell::new(None) };
}

/// The hook's work: blur `hand.color` in place. Off frees the textures.
pub fn apply(hand: &mut HandDrawn<'_>) {
    let strength = m::strength();
    BLUR.with(|cell| {
        let mut slot = cell.borrow_mut();
        if strength <= 0.0 {
            *slot = None;
            return;
        }
        let texture_format = hand.color.format();
        if !slot
            .as_ref()
            .is_some_and(|b| b.format == hand.color_format && b.texture_format == texture_format)
        {
            *slot = Some(Blur::new(hand.device, hand.color_format, texture_format));
        }
        if let Some(blur) = slot.as_mut() {
            blur.draw(hand, strength);
        }
    });
}

impl Blur {
    fn new(
        device: &wgpu::Device,
        format: wgpu::TextureFormat,
        texture_format: wgpu::TextureFormat,
    ) -> Self {
        let layout = device.create_bind_group_layout(&wgpu::BindGroupLayoutDescriptor {
            label: Some("Incari motion blur"),
            entries: &[wgpu::BindGroupLayoutEntry {
                binding: 0,
                visibility: wgpu::ShaderStages::FRAGMENT,
                ty: wgpu::BindingType::Texture {
                    sample_type: wgpu::TextureSampleType::Float { filterable: false },
                    view_dimension: wgpu::TextureViewDimension::D2,
                    multisampled: false,
                },
                count: None,
            }],
        });
        let pipeline_layout = device.create_pipeline_layout(&wgpu::PipelineLayoutDescriptor {
            label: Some("Incari motion blur"),
            bind_group_layouts: &[Some(&layout)],
            ..Default::default()
        });
        let module = device.create_shader_module(wgpu::ShaderModuleDescriptor {
            label: Some("Incari motion blur"),
            source: wgpu::ShaderSource::Wgsl(SHADER.into()),
        });
        // The history over the frame by the blend constant (keep): history * keep + frame * (1 - keep).
        let mix = wgpu::BlendComponent {
            src_factor: wgpu::BlendFactor::Constant,
            dst_factor: wgpu::BlendFactor::OneMinusConstant,
            operation: wgpu::BlendOperation::Add,
        };
        let pipeline = device.create_render_pipeline(&wgpu::RenderPipelineDescriptor {
            label: Some("Incari motion blur"),
            layout: Some(&pipeline_layout),
            vertex: wgpu::VertexState {
                module: &module,
                entry_point: Some("vs"),
                compilation_options: Default::default(),
                buffers: &[],
            },
            primitive: Default::default(),
            depth_stencil: None,
            multisample: Default::default(),
            fragment: Some(wgpu::FragmentState {
                module: &module,
                entry_point: Some("fs"),
                compilation_options: Default::default(),
                targets: &[Some(wgpu::ColorTargetState {
                    format,
                    blend: Some(wgpu::BlendState {
                        color: mix,
                        alpha: mix,
                    }),
                    write_mask: wgpu::ColorWrites::ALL,
                })],
            }),
            multiview_mask: None,
            cache: None,
        });
        Self {
            format,
            texture_format,
            layout,
            pipeline,
            history: None,
            last: None,
            run: m::Run::default(),
        }
    }

    fn draw(&mut self, hand: &mut HandDrawn<'_>, strength: f32) {
        let now = horizon_os::time::Instant::now();
        let seconds = self
            .last
            .map_or(1.0 / 60.0, |last| now.duration_since(last).as_secs_f32());
        self.last = Some(now);
        let follows = self.run.follows(m::frames());
        if !self.history.as_ref().is_some_and(|h| h.size == hand.size) {
            self.history = Some(self.history_for(hand.device, hand.size));
        }
        let Some(history) = self.history.as_mut() else {
            return;
        };
        if history.valid && follows {
            let keep = f64::from(m::keep(strength, seconds));
            let mut pass = hand.encoder.begin_render_pass(&wgpu::RenderPassDescriptor {
                label: Some("Incari motion blur"),
                color_attachments: &[Some(wgpu::RenderPassColorAttachment {
                    view: hand.color_view,
                    resolve_target: None,
                    depth_slice: None,
                    ops: wgpu::Operations {
                        load: wgpu::LoadOp::Load,
                        store: wgpu::StoreOp::Store,
                    },
                })],
                ..Default::default()
            });
            pass.set_pipeline(&self.pipeline);
            pass.set_bind_group(0, &history.group, &[]);
            pass.set_blend_constant(wgpu::Color {
                r: keep,
                g: keep,
                b: keep,
                a: keep,
            });
            pass.draw(0..3, 0..1);
        }
        // The mix (or, after a frame without the world, the frame as it is) is the next history.
        hand.encoder.copy_texture_to_texture(
            hand.color.as_image_copy(),
            history.texture.as_image_copy(),
            wgpu::Extent3d {
                width: hand.size[0],
                height: hand.size[1],
                depth_or_array_layers: 1,
            },
        );
        history.valid = true;
    }

    /// A history of `size`, read through a view in the frame view's format, so the blend mixes
    /// the colours as the frame's view holds them.
    fn history_for(&self, device: &wgpu::Device, size: [u32; 2]) -> History {
        let view_formats = [self.format];
        let texture = device.create_texture(&wgpu::TextureDescriptor {
            label: Some("Incari motion blur history"),
            size: wgpu::Extent3d {
                width: size[0].max(1),
                height: size[1].max(1),
                depth_or_array_layers: 1,
            },
            mip_level_count: 1,
            sample_count: 1,
            dimension: wgpu::TextureDimension::D2,
            format: self.texture_format,
            usage: wgpu::TextureUsages::TEXTURE_BINDING | wgpu::TextureUsages::COPY_DST,
            view_formats: if self.format == self.texture_format {
                &[]
            } else {
                &view_formats
            },
        });
        let view = texture.create_view(&wgpu::TextureViewDescriptor {
            format: Some(self.format),
            ..Default::default()
        });
        let group = device.create_bind_group(&wgpu::BindGroupDescriptor {
            label: Some("Incari motion blur history"),
            layout: &self.layout,
            entries: &[wgpu::BindGroupEntry {
                binding: 0,
                resource: wgpu::BindingResource::TextureView(&view),
            }],
        });
        History {
            size,
            texture,
            group,
            valid: false,
        }
    }
}
