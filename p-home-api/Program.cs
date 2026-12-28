using Microsoft.AspNetCore.Diagnostics.HealthChecks;
using Microsoft.EntityFrameworkCore;
using PHome.Api.Data;
using PHome.Api.Health;
using PHome.Api.Security;

namespace PHome.Api;

public class Program
{
    public static void Main(string[] args)
    {
        var builder = WebApplication.CreateBuilder(args);

        builder.Services.AddControllers();
        builder.Services.AddOpenApi();
        builder.Services.AddAuthorization();

        builder.Services.AddScoped<TenantContext>();
        builder.Services.AddScoped<TenantConnectionInterceptor>();
        builder.Services.AddDbContext<PHomeDbContext>((serviceProvider, options) =>
        {
            var connectionString = builder.Configuration.GetConnectionString("PHome");
            options.UseNpgsql(connectionString)
                .AddInterceptors(serviceProvider.GetRequiredService<TenantConnectionInterceptor>());
        });

        builder.Services.AddScoped<DatabaseHealthCheck>();
        builder.Services.AddHealthChecks()
            .AddCheck<DatabaseHealthCheck>("postgresql");

        var allowedOrigins = builder.Configuration.GetSection("Cors:AllowedOrigins").Get<string[]>()
            ?? ["http://localhost:3000"];
        builder.Services.AddCors(options =>
        {
            options.AddPolicy("AdminWeb", policy =>
                policy.WithOrigins(allowedOrigins)
                    .AllowAnyHeader()
                    .AllowAnyMethod());
        });

        var app = builder.Build();

        if (app.Environment.IsDevelopment())
        {
            app.MapOpenApi();
        }

        app.UseCors("AdminWeb");
        app.UseWhen(
            context => context.Request.Path.StartsWithSegments("/api/v1/tenants") ||
                       context.Request.Path.StartsWithSegments("/api/v1/buildings"),
            tenantApp => tenantApp.UseMiddleware<TenantContextMiddleware>());
        app.UseAuthorization();
        app.MapControllers();

        app.MapGet("/api/v1/info", () => new
        {
            name = "P-Home API",
            version = "1.0",
            status = "running"
        })
        .WithName("GetApiInfo");

        app.MapHealthChecks("/health/live", new HealthCheckOptions
        {
            Predicate = _ => false
        });
        app.MapHealthChecks("/health/ready");

        app.Run();
    }
}
